package com.escaque.app.ui.play

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.escaque.app.data.BoardPrefs
import com.escaque.app.data.Settings
import com.escaque.app.media.SoundManager
import com.escaque.app.ui.base.factory
import com.escaque.chess.EngineInfo
import com.escaque.chess.Game
import com.escaque.chess.GameStatus
import com.escaque.chess.Move
import com.escaque.chess.PlayedMove
import com.escaque.chess.Position
import com.escaque.chess.Score
import com.escaque.chess.Side
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface PlayStatus {
    data object YourTurn : PlayStatus
    data object YourTurnCheck : PlayStatus
    data object Thinking : PlayStatus
    data object EngineUnavailable : PlayStatus
    data object Resigned : PlayStatus
    data class Over(val status: GameStatus, val youWin: Boolean) : PlayStatus
}

data class PlayState(
    val position: Position = Position.startPosition(),
    val animate: Move? = null,
    val lastMove: Move? = null,
    val player: Side = Side.WHITE,
    val skill: Int = 8,
    val flipped: Boolean = false,
    val interactive: Boolean = true,
    val thinking: Boolean = false,
    val status: PlayStatus = PlayStatus.YourTurn,
    val moves: String = "",
    val hintArrow: Move? = null,
    val score: Score? = null,
    val showEval: Boolean = true,
    val board: BoardPrefs = BoardPrefs(),
)

enum class EvalKind { BAR, HINT }

sealed interface PlayEvent {
    data class BestMove(val fen: String, val millis: Long, val skill: Int) : PlayEvent
    data class Evaluate(val fen: String, val millis: Long, val kind: EvalKind) : PlayEvent
    data object AskNewGame : PlayEvent
    data class GameOver(val status: PlayStatus.Over) : PlayEvent
}

class PlayViewModel(
    private val settings: Settings,
    private val sounds: SoundManager,
    handle: SavedStateHandle,
) : ViewModel() {

    private val _state = MutableStateFlow(PlayState(skill = settings.engineSkill, board = settings.boardPrefs()))
    val state: StateFlow<PlayState> = _state.asStateFlow()

    private val _events = Channel<PlayEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var game = Game(Position.START_FEN)

    init {
        val fen = handle.get<String>(KEY_FEN)
        val side = handle.get<String>(KEY_SIDE)?.let { if (it == "b") Side.BLACK else Side.WHITE }
        if (fen != null) {
            newGame(fen, side ?: Position.fromFen(fen).sideToMove, settings.engineSkill)
        } else {
            newGame(Position.START_FEN, Side.WHITE, settings.engineSkill)
            send(PlayEvent.AskNewGame)
        }
    }

    /** Vuelve a leer las preferencias del tablero. */
    fun refreshBoard() = _state.update { it.copy(board = settings.boardPrefs()) }

    /** Empieza una partida nueva desde la posición inicial. */
    fun startNew(side: Side, skill: Int) = newGame(Position.START_FEN, side, skill)

    /** Juega la jugada del usuario y pide la respuesta del motor. */
    fun onUserMove(move: Move) {
        val s = _state.value
        if (game.position.sideToMove != s.player || game.status().isOver || s.status == PlayStatus.Resigned) return
        val played = game.play(move) ?: return
        _state.update { it.copy(hintArrow = null) }
        afterMove(played)
        if (!game.status().isOver) askEngineMove()
    }

    /** Recibe la jugada del motor; se ignora si la posición ya ha cambiado. */
    fun onBestMove(fen: String, uci: String?) {
        _state.update { it.copy(thinking = false, interactive = true) }
        if (game.position.toFen() != fen) return
        val played = uci?.let { game.playUci(it) }
        if (played != null) afterMove(played) else updateStatus()
        refreshEval()
    }

    /** Recibe la evaluación del motor para la barra o para la pista. */
    fun onEvaluation(fen: String, kind: EvalKind, info: EngineInfo?) {
        if (kind == EvalKind.HINT) _state.update { it.copy(thinking = false) }
        if (info == null || game.position.toFen() != fen) return
        _state.update {
            it.copy(
                score = info.score,
                hintArrow = if (kind == EvalKind.HINT) info.bestMove?.let { m -> Move.fromUci(m) } else it.hintArrow,
            )
        }
    }

    /** Avisa de que el motor no ha arrancado. */
    fun onEngineFailed() = _state.update { it.copy(thinking = false, interactive = true, status = PlayStatus.EngineUnavailable) }

    /** Deshace hasta que vuelva a tocar al usuario. */
    fun undo() {
        val player = _state.value.player
        if (game.undo() == null) return
        while (game.position.sideToMove != player && game.undo() != null) Unit
        _state.update {
            it.copy(position = game.position, animate = null, lastMove = game.lastMove?.move, hintArrow = null, thinking = false, interactive = true)
        }
        updateStatus()
        refreshEval()
        if (game.position.sideToMove != player) askEngineMove()
    }

    /** Pide al motor la mejor jugada para el usuario. */
    fun hint() {
        if (game.position.sideToMove != _state.value.player || game.status().isOver) return
        _state.update { it.copy(thinking = true) }
        send(PlayEvent.Evaluate(game.position.toFen(), 1000, EvalKind.HINT))
    }

    /** Gira el tablero. */
    fun flip() = _state.update { it.copy(flipped = !it.flipped) }

    /** Muestra u oculta la barra de evaluación. */
    fun toggleEval() {
        _state.update { it.copy(showEval = !it.showEval) }
        refreshEval()
    }

    /** Abandona la partida. */
    fun resign() {
        if (game.status().isOver) return
        sounds.play(SoundManager.Effect.GAME_END)
        _state.update { it.copy(status = PlayStatus.Resigned, interactive = false, thinking = false) }
    }

    /** Prepara una partida desde [fen] con el bando y el nivel elegidos. */
    private fun newGame(fen: String, side: Side, skill: Int) {
        game = Game(fen)
        _state.update {
            it.copy(
                position = game.position,
                animate = null,
                lastMove = null,
                player = side,
                skill = skill,
                flipped = side == Side.BLACK,
                interactive = true,
                thinking = false,
                hintArrow = null,
                score = null,
            )
        }
        updateStatus()
        if (game.position.sideToMove != side) askEngineMove() else refreshEval()
    }

    /** Pide al motor que juegue. */
    private fun askEngineMove() {
        _state.update { it.copy(thinking = true, interactive = false, status = PlayStatus.Thinking) }
        send(PlayEvent.BestMove(game.position.toFen(), settings.engineMoveTime, _state.value.skill))
    }

    /** Pide una evaluación rápida para la barra. */
    private fun refreshEval() {
        if (!_state.value.showEval || game.status().isOver) return
        send(PlayEvent.Evaluate(game.position.toFen(), 400, EvalKind.BAR))
    }

    /** Muestra la jugada hecha, con su sonido, y comprueba si ha acabado la partida. */
    private fun afterMove(played: PlayedMove) {
        sounds.playMove(played.isCapture, played.isCheck)
        _state.update { it.copy(position = played.after, animate = played.move, lastMove = played.move) }
        updateStatus()
        val over = _state.value.status as? PlayStatus.Over ?: return
        sounds.play(SoundManager.Effect.GAME_END)
        send(PlayEvent.GameOver(over))
    }

    /** Calcula el texto de estado y la lista de jugadas. */
    private fun updateStatus() {
        val player = _state.value.player
        val status = game.status()
        val next = when {
            status.isOver -> PlayStatus.Over(status, game.winner() == player)
            game.position.sideToMove == player -> if (game.position.isCheck()) PlayStatus.YourTurnCheck else PlayStatus.YourTurn
            else -> PlayStatus.Thinking
        }
        _state.update { it.copy(status = next, moves = game.moveText(), interactive = !status.isOver && it.interactive) }
    }

    /** Envía un aviso a la pantalla. */
    private fun send(event: PlayEvent) {
        viewModelScope.launch { _events.send(event) }
    }

    companion object {
        const val KEY_FEN = "fen"
        const val KEY_SIDE = "side"

        val Factory = factory { c, handle -> PlayViewModel(c.settings, c.sounds, handle) }
    }
}
