package com.escaque.app.ui.puzzle

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.escaque.api.dto.ColeccionDto
import com.escaque.app.R
import com.escaque.app.data.AttemptOutcome
import com.escaque.app.databinding.ActivityPuzzleBinding
import com.escaque.app.databinding.SheetResultBinding
import com.escaque.app.engine.ChessEngine
import com.escaque.app.engine.EngineFactory
import com.escaque.app.ui.base.BaseActivity
import com.escaque.app.ui.common.ChessUi
import com.escaque.app.ui.common.message
import com.escaque.app.ui.help.HelpActivity
import com.escaque.app.ui.play.PlayActivity
import com.escaque.chess.Position
import com.escaque.chess.Puzzle
import com.escaque.chess.Side
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.NumberFormat

class PuzzleActivity : BaseActivity() {

    private lateinit var binding: ActivityPuzzleBinding
    private val vm: PuzzleViewModel by viewModels { PuzzleViewModel.Factory }
    private var engine: ChessEngine? = null
    private var engineJob: Job? = null
    private var shownItem: PlayItem? = null
    private var shownPosition: Position? = null
    private var shownFeedback: Feedback? = null

    /** Prepara el tablero, los botones y la escucha del ViewModel. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPuzzleBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.toolbar.setOnMenuItemClickListener { onMenu(it.itemId) }

        binding.board.interactive = false
        binding.board.onMove = vm::onUserMove
        binding.board.onPromotion = { side, choose -> ChessUi.askPromotion(this, side, choose) }

        binding.btnHint.setOnClickListener { vm.hint() }
        binding.btnSolution.setOnClickListener { vm.showSolutionStep() }
        binding.btnUndo.setOnClickListener { vm.undo() }
        binding.btnNext.setOnClickListener { vm.skip() }
        binding.btnRetry.setOnClickListener { recreate() }

        vm.state.collectWhileStarted { render(it) }
        vm.events.collectWhileStarted { onEvent(it) }
    }

    /** Aplica los cambios de Ajustes al volver a la pantalla. */
    override fun onResume() {
        super.onResume()
        vm.refreshBoard()
    }

    /** Cierra el motor al salir. */
    override fun onDestroy() {
        engine?.close()
        super.onDestroy()
    }

    /** Pinta el puzzle, el tablero, el mensaje y el reloj. */
    private fun render(s: PuzzleState) {
        binding.loading.isVisible = s.loading
        binding.errorState.isVisible = s.error != null
        binding.errorText.text = s.error?.message(this)
        if (s.finished) {
            finish()
            return
        }
        val item = s.item ?: return
        if (item != shownItem) showHeader(item)

        binding.board.usePrefs(s.board)
        s.position?.let { pos ->
            if (pos !== shownPosition) {
                binding.board.setPosition(pos, animate = s.animate, last = s.lastMove)
                shownPosition = pos
            }
        }
        binding.board.interactive = s.interactive
        binding.board.hintSquare = s.hintSquare
        binding.board.hintArrow = s.hintArrow
        binding.board.invalidate()

        s.feedback?.let { if (it != shownFeedback) showFeedback(it, s.board.animations) }
        binding.movesText.text = s.moves
        binding.movesScroll.post { binding.movesScroll.fullScroll(View.FOCUS_RIGHT) }
        binding.btnUndo.isEnabled = s.canUndo
        binding.timer.text = ChessUi.formatMillis(s.elapsedMs)
        binding.engineProgress.isVisible = s.thinking
        binding.toolbar.menu.findItem(R.id.action_save)?.isVisible = s.canSave
    }

    /** Pinta el título, el bando y el objetivo de un puzzle nuevo. */
    private fun showHeader(item: PlayItem) {
        shownItem = item
        val p = item.puzzle
        binding.toolbar.title = if (item.remoteId != null) getString(R.string.puzzle_n_of_m, item.index + 1, item.total)
        else ChessUi.title(this, p)
        binding.toolbar.subtitle = p.rating?.let { getString(R.string.rating_value, it) }
            ?: getString(R.string.difficulty_of_ten, p.difficulty)
        binding.sideText.setText(if (p.player == Side.WHITE) R.string.side_white else R.string.side_black)
        binding.sideDot.setBackgroundResource(if (p.player == Side.WHITE) R.drawable.bg_side_white else R.drawable.bg_side_black)
        binding.goalTitle.text = goalTitle(p)
        binding.board.flipped = p.player == Side.BLACK
        binding.board.movableSide = p.player
        binding.toolbar.menu.findItem(R.id.action_related)?.isVisible = p.parentId != null
    }

    /** Devuelve el objetivo: mate en N, mejor jugada o el del estudio. */
    private fun goalTitle(p: Puzzle): String {
        val last = p.root.mainline().lastOrNull()
        return when {
            p.rating == null -> ChessUi.goalText(this, p)
            last?.position?.isCheckmate() == true -> getString(R.string.goal_mate_in, p.playerMoves)
            p.playerMoves <= 1 -> getString(R.string.goal_best_move)
            else -> getString(R.string.goal_best_line, p.playerMoves)
        }
    }

    /** Reacciona a los avisos de una sola vez del ViewModel. */
    private fun onEvent(e: PuzzleEvent) {
        when (e) {
            is PuzzleEvent.Flash -> binding.board.flash(e.square, ContextCompat.getColor(this, R.color.board_check))
            is PuzzleEvent.Announce -> binding.board.announceForAccessibility(ChessUi.spokenMove(this, e.san))
            is PuzzleEvent.Evaluate -> evaluate(e)
            is PuzzleEvent.Finished -> showResult(e.result)
            is PuzzleEvent.ChooseCollection -> chooseCollection(e.collections)
            is PuzzleEvent.OpenPlay -> startActivity(PlayActivity.intent(this, e.fen, e.side))
            is PuzzleEvent.Message -> snack(binding.root, e.text.get(this))
            is PuzzleEvent.Failed -> snack(binding.root, e.error.message(this))
        }
    }

    /** Ejecuta el motor y devuelve el resultado al ViewModel. */
    private fun evaluate(e: PuzzleEvent.Evaluate) {
        engineJob?.cancel()
        engineJob = lifecycleScope.launch {
            val result = runCatching { engine().evaluate(e.fen, e.millis) }
            result.onSuccess { vm.onEngineResult(e.request, it) }.onFailure { vm.onEngineFailed() }
        }
    }

    /** Arranca Stockfish la primera vez que hace falta. */
    private suspend fun engine(): ChessEngine {
        val e = engine ?: EngineFactory.create(this, binding.engineHost).also { engine = it }
        e.start()
        return e
    }

    /** Atiende las opciones del menú superior. */
    private fun onMenu(id: Int): Boolean {
        when (id) {
            R.id.action_help -> startActivity(Intent(this, HelpActivity::class.java))
            R.id.action_analyze -> vm.analyze()
            R.id.action_flip -> binding.board.flipped = !binding.board.flipped
            R.id.action_restart -> vm.restart()
            R.id.action_play_from_here -> vm.playFromHere()
            R.id.action_related -> vm.openRelated()
            R.id.action_save -> vm.chooseCollection()
            else -> return false
        }
        return true
    }

    /** Muestra la lista de colecciones propias para guardar el puzzle. */
    private fun chooseCollection(mine: List<ColeccionDto>) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.save_to_collection)
            .setItems(mine.map { it.nombre }.toTypedArray()) { _, which -> vm.saveTo(mine[which]) }
            .show()
    }

    /** Muestra la hoja con el resultado del puzzle. */
    private fun showResult(r: PuzzleResult) {
        val dialog = BottomSheetDialog(this)
        val b = SheetResultBinding.inflate(layoutInflater)
        b.resultTitle.text = getString(
            when {
                r.firstTry && r.mate -> R.string.result_mate_first_try
                r.firstTry -> R.string.result_first_try
                r.solved -> R.string.result_solved
                else -> R.string.result_seen
            },
        )
        b.resultIcon.setImageResource(if (r.solved) R.drawable.ic_check_circle else R.drawable.ic_visibility)
        b.resultIcon.imageTintList = ContextCompat.getColorStateList(this, if (r.solved) R.color.success else R.color.gold)
        b.resultSolution.text = r.solution
        b.resultDetail.text = getString(R.string.result_detail, r.mistakes, r.hints, ChessUi.formatMillis(r.elapsedMs))
        showOutcome(b, r)

        b.btnResultNext.setOnClickListener { dialog.dismiss(); vm.next() }
        b.btnResultBack.isVisible = r.inCollection
        b.btnResultBack.setOnClickListener { dialog.dismiss(); finish() }
        b.btnResultRetry.setOnClickListener { dialog.dismiss(); vm.restart() }
        b.btnResultPlay.isVisible = r.canPlayOn
        b.btnResultPlay.setOnClickListener { dialog.dismiss(); vm.playFromHere() }
        dialog.setContentView(b.root)
        dialog.show()
    }

    /** Pinta la experiencia, el rating y la racha, o el motivo de no tenerlos. */
    private fun showOutcome(b: SheetResultBinding, r: PuzzleResult) {
        when (val outcome = r.outcome) {
            is AttemptOutcome.Saved -> {
                val res = outcome.result
                val diff = res.ratingDespues - res.ratingAntes
                b.tiles.isVisible = true
                b.xpValue.text = getString(R.string.result_xp, res.xpGanada)
                b.ratingValue.text = NumberFormat.getIntegerInstance().format(res.ratingDespues)
                b.ratingLabel.text = getString(R.string.result_rating_label, if (diff >= 0) "+$diff" else "$diff")
                b.streakValue.text = getString(R.string.streak_days, res.rachaActual)
                b.resultNote.isVisible = res.logrosNuevos.isNotEmpty()
                b.resultNote.text = res.logrosNuevos.joinToString("\n") { getString(R.string.result_achievement, it.nombre) }
            }
            AttemptOutcome.Queued -> showNote(b, getString(R.string.attempt_queued_title) + ". " + getString(R.string.attempt_queued_text))
            AttemptOutcome.NotSent -> if (r.inCollection && r.guest) showNote(b, getString(R.string.result_guest))
            AttemptOutcome.Rejected -> showNote(b, getString(R.string.error_session))
            null -> Unit
        }
    }

    /** Muestra una nota bajo el resultado. */
    private fun showNote(b: SheetResultBinding, text: String) {
        b.resultNote.isVisible = true
        b.resultNote.text = text
    }

    /** Pinta el mensaje bajo el tablero con su icono y color. */
    private fun showFeedback(f: Feedback, animate: Boolean) {
        shownFeedback = f
        binding.feedbackTitle.isVisible = f.title != null
        binding.feedbackTitle.text = f.title?.get(this)
        binding.feedbackText.text = f.text.get(this)
        val (icon, color, bg) = when (f.kind) {
            FeedbackKind.INFO -> Triple(R.drawable.ic_info, R.color.info, R.drawable.bg_feedback)
            FeedbackKind.GOOD -> Triple(R.drawable.ic_check_circle, R.color.success, R.drawable.bg_alert_success)
            FeedbackKind.BAD -> Triple(R.drawable.ic_cancel, R.color.error, R.drawable.bg_alert_error)
        }
        binding.feedback.setBackgroundResource(bg)
        binding.feedbackIcon.setImageResource(icon)
        binding.feedbackIcon.imageTintList = ContextCompat.getColorStateList(this, color)
        if (animate) {
            binding.feedback.alpha = 0.4f
            binding.feedback.animate().alpha(1f).setDuration(200).start()
        }
    }

    companion object {
        /** Intent para jugar los finales de la app empezando por uno. */
        fun local(context: Context, puzzleId: String?): Intent =
            Intent(context, PuzzleActivity::class.java).putExtra(PuzzleViewModel.KEY_LOCAL_ID, puzzleId)

        /** Intent para jugar una colección empezando por el puzzle [index]. */
        fun collection(context: Context, collectionId: Long, index: Int): Intent = Intent(context, PuzzleActivity::class.java)
            .putExtra(PuzzleViewModel.KEY_COLLECTION, collectionId)
            .putExtra(PuzzleViewModel.KEY_INDEX, index)
    }
}
