package com.escaque.app.ui.puzzle

import android.os.SystemClock
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.escaque.api.ApiError
import com.escaque.api.ApiResult
import com.escaque.api.dto.ColeccionDto
import com.escaque.api.dto.IntentoRequest
import com.escaque.app.R
import com.escaque.app.data.AccountRepository
import com.escaque.app.data.AttemptOutcome
import com.escaque.app.data.BoardPrefs
import com.escaque.app.data.CollectionRepository
import com.escaque.app.data.PuzzleRepository
import com.escaque.app.data.Settings
import com.escaque.app.data.local.LocalPuzzleSource
import com.escaque.app.data.session.SessionStore
import com.escaque.app.media.SoundManager
import com.escaque.app.ui.base.factory
import com.escaque.app.ui.common.UiText
import com.escaque.chess.Attempt
import com.escaque.chess.EngineInfo
import com.escaque.chess.Game
import com.escaque.chess.Goal
import com.escaque.chess.Move
import com.escaque.chess.PgnNode
import com.escaque.chess.Position
import com.escaque.chess.Puzzle
import com.escaque.chess.PuzzleKind
import com.escaque.chess.PuzzleSession
import com.escaque.chess.Side
import com.escaque.chess.UciParser
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface Playlist {
    data class Local(val startId: String?) : Playlist
    data class Remote(val collectionId: Long, val startIndex: Int) : Playlist
}

data class PlayItem(val puzzle: Puzzle, val remoteId: Long?, val index: Int, val total: Int)

enum class FeedbackKind { INFO, GOOD, BAD }

data class Feedback(val title: UiText?, val text: UiText, val kind: FeedbackKind)

data class PuzzleState(
    val item: PlayItem? = null,
    val loading: Boolean = true,
    val error: ApiError? = null,
    val finished: Boolean = false,
    val position: Position? = null,
    val animate: Move? = null,
    val lastMove: Move? = null,
    val interactive: Boolean = false,
    val hintSquare: Int? = null,
    val hintArrow: Move? = null,
    val feedback: Feedback? = null,
    val moves: String = "",
    val canUndo: Boolean = false,
    val elapsedMs: Long = 0,
    val thinking: Boolean = false,
    val canSave: Boolean = false,
    val board: BoardPrefs = BoardPrefs(),
)

data class PuzzleResult(
    val solved: Boolean,
    val firstTry: Boolean,
    val mate: Boolean,
    val mistakes: Int,
    val hints: Int,
    val elapsedMs: Long,
    val solution: String,
    val outcome: AttemptOutcome?,
    val inCollection: Boolean,
    val canPlayOn: Boolean,
    val guest: Boolean,
)

sealed interface EngineRequest {
    data class WrongMove(val san: String) : EngineRequest
    data object Analysis : EngineRequest
}

sealed interface PuzzleEvent {
    data class Flash(val square: Int) : PuzzleEvent
    data class Announce(val san: String) : PuzzleEvent
    data class Evaluate(val fen: String, val millis: Long, val request: EngineRequest) : PuzzleEvent
    data class Finished(val result: PuzzleResult) : PuzzleEvent
    data class ChooseCollection(val collections: List<ColeccionDto>) : PuzzleEvent
    data class OpenPlay(val fen: String, val side: Side) : PuzzleEvent
    data class Message(val text: UiText) : PuzzleEvent
    data class Failed(val error: ApiError) : PuzzleEvent
}

class PuzzleViewModel(
    private val localPuzzles: LocalPuzzleSource,
    private val collections: CollectionRepository,
    private val puzzles: PuzzleRepository,
    private val account: AccountRepository,
    private val session: SessionStore,
    private val settings: Settings,
    private val sounds: SoundManager,
    handle: SavedStateHandle,
) : ViewModel() {

    private val _state = MutableStateFlow(PuzzleState(board = settings.boardPrefs()))
    val state: StateFlow<PuzzleState> = _state.asStateFlow()

    private val _events = Channel<PuzzleEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val playlist: Playlist = playlistFrom(handle)
    private var remote: List<Puzzle> = emptyList()
    private var remoteIds: List<Long> = emptyList()
    private var myCollections: List<ColeccionDto> = emptyList()
    private var game: PuzzleSession? = null
    private var startedAt = 0L
    private var recorded = false
    private var busy = false
    private var timer: Job? = null

    init {
        viewModelScope.launch { loadPlaylist() }
        if (session.isLoggedIn) viewModelScope.launch {
            val me = session.user?.id
            myCollections = (collections.mine() as? ApiResult.Ok)?.value?.data.orEmpty().filter { it.id > 0 && it.autorId == me }
        }
    }

    /** Vuelve a leer las preferencias del tablero al volver de Ajustes. */
    fun refreshBoard() = _state.update { it.copy(board = settings.boardPrefs()) }

    /** Procesa la jugada que hace el usuario en el tablero. */
    fun onUserMove(move: Move) {
        val g = game ?: return
        if (busy || g.isSolved) {
            showCurrent()
            return
        }
        clearHints()
        val before = g.position
        val san = before.toSan(move)
        when (val result = g.attempt(move)) {
            is Attempt.Correct -> onCorrect(move, result)
            is Attempt.KnownMistake -> onMistake(move, before.play(move), san, result.refutation)
            Attempt.Wrong -> onMistake(move, before.play(move), san, null)
            Attempt.Illegal -> showCurrent()
        }
    }

    /** Muestra la pieza que hay que mover y, la segunda vez, la jugada. */
    fun hint() {
        val g = game ?: return
        if (busy || g.isSolved) return
        val expected = g.expectedMove() ?: return
        val move = expected.move ?: return
        if (_state.value.hintSquare == null) {
            g.useHint()
            _state.update { it.copy(hintSquare = move.from) }
            feedback(null, UiText.of(R.string.feedback_hint_piece), FeedbackKind.INFO)
        } else {
            _state.update { it.copy(hintArrow = move) }
            feedback(null, UiText.of(R.string.feedback_hint_move, expected.displaySan), FeedbackKind.INFO)
        }
    }

    /** Juega el siguiente paso de la solución. */
    fun showSolutionStep() {
        val g = game ?: return
        if (busy || g.isSolved) return
        clearHints()
        val steps = g.showNextSolutionStep()
        val mine = steps.firstOrNull() ?: return
        busy = true
        viewModelScope.launch {
            showNode(mine)
            feedback(null, UiText.of(R.string.feedback_solution_move, mine.displaySan), FeedbackKind.INFO)
            steps.getOrNull(1)?.let {
                delay(600)
                showNode(it)
            }
            busy = false
            if (g.isSolved) onSolved() else updateInteractive()
        }
    }

    /** Deshace la última jugada del usuario. */
    fun undo() {
        val g = game ?: return
        if (busy || g.isSolved) return
        clearHints()
        if (g.undo()) {
            showCurrent()
            feedback(null, UiText.of(R.string.feedback_undone), FeedbackKind.INFO)
        }
    }

    /** Pasa al siguiente puzzle; si ya se había empezado, cuenta como fallado. */
    fun skip() {
        val g = game ?: return
        viewModelScope.launch {
            if (!recorded && g.current !== g.puzzle.root) record(solved = false)
            next()
        }
    }

    /** Abre el siguiente puzzle de la lista. */
    fun next() {
        val current = _state.value.item ?: return
        when (playlist) {
            is Playlist.Local -> viewModelScope.launch { showLocal(localPuzzles.next(current.puzzle.id)) }
            is Playlist.Remote -> if (current.index + 1 < remote.size) showRemote(current.index + 1)
            else _state.update { it.copy(finished = true) }
        }
    }

    /** Empieza otra vez el puzzle actual. */
    fun restart() {
        _state.value.item?.let { begin(it) }
    }

    /** Abre el estudio relacionado con el final actual. */
    fun openRelated() {
        val id = _state.value.item?.puzzle?.parentId ?: return
        viewModelScope.launch { showLocal(localPuzzles.get(id)) }
    }

    /** Pide abrir la partida contra el motor desde la posición actual. */
    fun playFromHere() {
        val g = game ?: return
        viewModelScope.launch { _events.send(PuzzleEvent.OpenPlay(g.position.toFen(), g.puzzle.player)) }
    }

    /** Pide elegir una colección propia para guardar el puzzle. */
    fun chooseCollection() {
        viewModelScope.launch {
            if (myCollections.isEmpty()) _events.send(PuzzleEvent.Message(UiText.of(R.string.save_to_collection_none)))
            else _events.send(PuzzleEvent.ChooseCollection(myCollections))
        }
    }

    /** Añade el puzzle actual a una colección propia. */
    fun saveTo(collection: ColeccionDto) {
        val id = _state.value.item?.remoteId ?: return
        viewModelScope.launch {
            when (val r = collections.addPuzzle(collection.id, id)) {
                is ApiResult.Ok -> _events.send(PuzzleEvent.Message(UiText.of(R.string.puzzle_added, collection.nombre)))
                is ApiResult.Fail -> if (r.error is ApiError.Conflict) _events.send(PuzzleEvent.Message(UiText.of(R.string.puzzle_already)))
                else _events.send(PuzzleEvent.Failed(r.error))
            }
        }
    }

    /** Pide a Stockfish que analice la posición actual. */
    fun analyze() {
        val g = game ?: return
        _state.update { it.copy(thinking = true) }
        feedback(null, UiText.of(R.string.engine_thinking), FeedbackKind.INFO)
        viewModelScope.launch { _events.send(PuzzleEvent.Evaluate(g.position.toFen(), 2000, EngineRequest.Analysis)) }
    }

    /** Recibe la respuesta del motor y la convierte en un mensaje. */
    fun onEngineResult(request: EngineRequest, info: EngineInfo?) {
        _state.update { it.copy(thinking = false) }
        val g = game ?: return
        if (info == null) return
        when (request) {
            EngineRequest.Analysis -> {
                val pos = g.position
                val line = UciParser.pvToSan(pos, info.pv, 6)
                _state.update { it.copy(hintArrow = info.bestMove?.let { m -> Move.fromUci(m) }) }
                feedback(null, UiText.of(R.string.engine_analysis, info.score.label, info.depth, Game.formatMoves(pos, line)), FeedbackKind.INFO)
            }
            is EngineRequest.WrongMove -> {
                val white = g.puzzle.player == Side.WHITE
                val pawns = if (white) info.score.pawns else -info.score.pawns
                val label = if (white) info.score.label else info.score.negate().label
                val stillGood = when (g.puzzle.goal) {
                    Goal.WIN -> pawns >= 3.0
                    Goal.DRAW -> pawns >= -0.7
                }
                val text = if (stillGood) R.string.engine_says_also_good else R.string.engine_says_bad
                feedback(UiText.of(R.string.feedback_wrong_title), UiText.of(text, request.san, label), FeedbackKind.BAD)
            }
        }
    }

    /** Avisa de que el motor no ha podido arrancar. */
    fun onEngineFailed() {
        _state.update { it.copy(thinking = false) }
        feedback(null, UiText.of(R.string.engine_unavailable), FeedbackKind.BAD)
    }

    /** Carga los puzzles de la colección o el primer final. */
    private suspend fun loadPlaylist() {
        when (playlist) {
            is Playlist.Local -> showLocal(playlist.startId?.let { localPuzzles.get(it) } ?: localPuzzles.next(null))
            is Playlist.Remote -> when (val r = collections.puzzles(playlist.collectionId)) {
                is ApiResult.Ok -> {
                    val items = r.value.data.sortedBy { it.orden }
                    val parsed = items.mapIndexedNotNull { i, cp ->
                        Puzzle.fromUci("S-${cp.puzzleId}", i + 1, cp.puzzle.fen, cp.puzzle.solucion, cp.puzzle.rating)?.let { it to cp.puzzleId }
                    }
                    remote = parsed.map { it.first }
                    remoteIds = parsed.map { it.second }
                    showRemote(playlist.startIndex)
                }
                is ApiResult.Fail -> _state.update { it.copy(loading = false, error = r.error) }
            }
        }
    }

    /** Muestra el puzzle número [index] de la colección. */
    private fun showRemote(index: Int) {
        val i = index.coerceIn(0, (remote.size - 1).coerceAtLeast(0))
        val puzzle = remote.getOrNull(i)
        if (puzzle == null) {
            _state.update { it.copy(loading = false, error = ApiError.NotFound) }
            return
        }
        begin(PlayItem(puzzle, remoteIds[i], i, remote.size))
    }

    /** Muestra un final incluido en la app. */
    private suspend fun showLocal(puzzle: Puzzle?) {
        if (puzzle == null) {
            _state.update { it.copy(loading = false, error = ApiError.NotFound) }
            return
        }
        begin(PlayItem(puzzle, null, puzzle.number - 1, localPuzzles.all().size))
    }

    /** Prepara un puzzle desde su posición inicial. */
    private fun begin(item: PlayItem) {
        val p = item.puzzle
        game = PuzzleSession(p)
        recorded = false
        busy = false
        startedAt = SystemClock.elapsedRealtime()
        val intro = when {
            item.remoteId != null -> R.string.puzzle_instructions
            p.kind == PuzzleKind.STUDY -> R.string.feedback_start_study
            else -> R.string.feedback_start_exercise
        }
        _state.update {
            it.copy(
                item = item,
                loading = false,
                error = null,
                position = p.start,
                animate = null,
                lastMove = null,
                interactive = true,
                hintSquare = null,
                hintArrow = null,
                feedback = Feedback(null, UiText.of(intro), FeedbackKind.INFO),
                moves = "",
                canUndo = false,
                elapsedMs = 0,
                canSave = item.remoteId != null && item.remoteId > 0 && session.isLoggedIn,
            )
        }
        startTimer()
    }

    /** Cuenta el tiempo que se lleva en el puzzle. */
    private fun startTimer() {
        timer?.cancel()
        timer = viewModelScope.launch {
            while (isActive) {
                _state.update { it.copy(elapsedMs = SystemClock.elapsedRealtime() - startedAt) }
                delay(1000)
            }
        }
    }

    /** Muestra la jugada correcta y la respuesta del rival. */
    private fun onCorrect(move: Move, r: Attempt.Correct) {
        val node = r.node
        showNode(node, move)
        val text = if (r.alternative) R.string.feedback_alternative else R.string.feedback_correct
        feedback(null, UiText.of(text, node.displaySan), FeedbackKind.GOOD)
        val reply = r.reply
        if (reply == null) {
            if (r.solved) onSolved()
            return
        }
        busy = true
        updateInteractive()
        viewModelScope.launch {
            delay(if (_state.value.board.animations) 450 else 150)
            showNode(reply)
            busy = false
            if (r.solved) onSolved()
            else {
                updateInteractive()
                feedback(null, UiText.of(R.string.feedback_your_turn, reply.displaySan), FeedbackKind.INFO)
            }
        }
    }

    /** Enseña la jugada equivocada, la refutación si la hay y vuelve atrás. */
    private fun onMistake(move: Move, after: Position, san: String, refutation: PgnNode?) {
        busy = true
        sounds.play(SoundManager.Effect.ERROR)
        sounds.vibrateError()
        _state.update { it.copy(position = after, animate = move, lastMove = move, interactive = false) }
        viewModelScope.launch { _events.send(PuzzleEvent.Flash(move.to)) }
        val text = if (refutation != null) UiText.of(R.string.feedback_known_mistake, san, refutation.displaySan)
        else UiText.of(R.string.feedback_wrong, san)
        feedback(UiText.of(R.string.feedback_wrong_title), text, FeedbackKind.BAD)
        viewModelScope.launch {
            val reply = refutation?.move
            if (reply != null) {
                delay(500)
                _state.update { it.copy(position = refutation.position, animate = reply, lastMove = reply) }
                delay(900)
            } else {
                delay(700)
            }
            busy = false
            showCurrent()
            if (refutation == null && settings.engineCheckWrongMoves) checkWithEngine(after, san)
        }
    }

    /** Pregunta al motor si la jugada que no está en la solución también vale. */
    private suspend fun checkWithEngine(after: Position, san: String) {
        if (after.isCheckmate()) {
            feedback(null, UiText.of(R.string.feedback_wrong_but_mate, san), FeedbackKind.INFO)
            return
        }
        _state.update { it.copy(thinking = true) }
        _events.send(PuzzleEvent.Evaluate(after.toFen(), 1200, EngineRequest.WrongMove(san)))
    }

    /** Termina el puzzle, guarda el intento y muestra el resultado. */
    private fun onSolved() {
        val g = game ?: return
        timer?.cancel()
        _state.update { it.copy(interactive = false) }
        sounds.play(SoundManager.Effect.SUCCESS)
        val clean = !g.solutionShown
        feedback(
            null,
            UiText.of(if (clean) R.string.feedback_solved else R.string.feedback_solution_seen),
            if (clean) FeedbackKind.GOOD else FeedbackKind.INFO,
        )
        viewModelScope.launch {
            val outcome = record(solved = clean)
            delay(400)
            val item = _state.value.item ?: return@launch
            val p = item.puzzle
            val inCollection = item.remoteId != null
            _events.send(
                PuzzleEvent.Finished(
                    PuzzleResult(
                        solved = clean,
                        firstTry = clean && g.mistakes == 0 && g.hintsUsed == 0,
                        mate = p.root.mainline().lastOrNull()?.position?.isCheckmate() == true,
                        mistakes = g.mistakes,
                        hints = g.hintsUsed,
                        elapsedMs = SystemClock.elapsedRealtime() - startedAt,
                        solution = p.solutionText(),
                        outcome = outcome,
                        inCollection = inCollection,
                        canPlayOn = !inCollection && !g.position.isCheckmate(),
                        guest = !session.isLoggedIn,
                    ),
                ),
            )
        }
    }

    /** Guarda el intento una sola vez por puzzle. */
    private suspend fun record(solved: Boolean): AttemptOutcome? {
        val g = game ?: return null
        val item = _state.value.item ?: return null
        if (recorded) return null
        recorded = true
        val id = item.remoteId
        if (id == null) {
            localPuzzles.record(item.puzzle.id, solved, if (solved) g.stars() else 0)
            return AttemptOutcome.NotSent
        }
        val seconds = ((SystemClock.elapsedRealtime() - startedAt) / 1000).toInt().coerceIn(0, 36000)
        val outcome = puzzles.submitAttempt(IntentoRequest(id, solved, g.mistakes, g.hintsUsed, seconds))
        if (outcome is AttemptOutcome.Saved) account.refresh()
        return outcome
    }

    /** Muestra una jugada de la solución con su sonido. */
    private fun showNode(node: PgnNode, move: Move? = node.move) {
        _state.update { it.copy(position = node.position, animate = move, lastMove = move) }
        node.san?.let { san ->
            sounds.playMove(capture = san.contains('x'), check = san.endsWith('+') || san.endsWith('#'))
            if (settings.boardReader) viewModelScope.launch { _events.send(PuzzleEvent.Announce(san)) }
        }
        updateMoves()
    }

    /** Vuelve a mostrar la posición del puzzle sin animar. */
    private fun showCurrent() {
        val g = game ?: return
        _state.update { it.copy(position = g.position, animate = null, lastMove = g.current.move) }
        updateMoves()
        updateInteractive()
    }

    /** Escribe las jugadas hechas hasta ahora. */
    private fun updateMoves() {
        val g = game ?: return
        val line = g.playedLine
        val text = if (line.isEmpty()) "" else Game.formatMoves(g.puzzle.start, line.map { it.displaySan })
        _state.update { it.copy(moves = text, canUndo = line.isNotEmpty()) }
    }

    /** Activa el tablero cuando le toca al usuario. */
    private fun updateInteractive() {
        val g = game ?: return
        _state.update { it.copy(interactive = !busy && !g.isSolved) }
    }

    /** Quita la casilla y la flecha de pista. */
    private fun clearHints() = _state.update { it.copy(hintSquare = null, hintArrow = null) }

    /** Cambia el mensaje bajo el tablero. */
    private fun feedback(title: UiText?, text: UiText, kind: FeedbackKind) =
        _state.update { it.copy(feedback = Feedback(title, text, kind)) }

    companion object {
        const val KEY_LOCAL_ID = "puzzle_id"
        const val KEY_COLLECTION = "coleccion_id"
        const val KEY_INDEX = "indice"

        val Factory = factory { c, handle ->
            PuzzleViewModel(c.localPuzzles, c.collections, c.puzzles, c.account, c.session, c.settings, c.sounds, handle)
        }

        /** Saca de los datos del Intent qué puzzles hay que jugar. */
        private fun playlistFrom(handle: SavedStateHandle): Playlist {
            val collectionId = handle.get<Long>(KEY_COLLECTION) ?: 0L
            return if (collectionId != 0L) Playlist.Remote(collectionId, handle.get<Int>(KEY_INDEX) ?: 0)
            else Playlist.Local(handle.get<String>(KEY_LOCAL_ID))
        }
    }
}
