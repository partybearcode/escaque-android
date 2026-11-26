package com.escaque.app.ui.play

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.escaque.app.R
import com.escaque.app.databinding.ActivityPlayBinding
import com.escaque.app.databinding.DialogNewGameBinding
import com.escaque.app.engine.ChessEngine
import com.escaque.app.engine.EngineFactory
import com.escaque.app.ui.base.BaseActivity
import com.escaque.app.ui.common.ChessUi
import com.escaque.chess.GameStatus
import com.escaque.chess.Position
import com.escaque.chess.Side
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class PlayActivity : BaseActivity() {

    private lateinit var binding: ActivityPlayBinding
    private val vm: PlayViewModel by viewModels { PlayViewModel.Factory }
    private var engine: ChessEngine? = null
    private var moveJob: Job? = null
    private var evalJob: Job? = null
    private var shownPosition: Position? = null

    /** Prepara el tablero, los botones y la escucha del ViewModel. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPlayBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_eval -> vm.toggleEval()
                R.id.action_resign -> confirmResign()
                else -> return@setOnMenuItemClickListener false
            }
            true
        }

        binding.board.onMove = vm::onUserMove
        binding.board.onPromotion = { side, choose -> ChessUi.askPromotion(this, side, choose) }
        binding.btnUndo.setOnClickListener { vm.undo() }
        binding.btnHint.setOnClickListener { vm.hint() }
        binding.btnFlip.setOnClickListener { vm.flip() }
        binding.btnNew.setOnClickListener { askNewGame() }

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

    /** Pinta el tablero, la evaluación y el estado de la partida. */
    private fun render(s: PlayState) {
        binding.board.usePrefs(s.board)
        if (s.position !== shownPosition) {
            binding.board.setPosition(s.position, animate = s.animate, last = s.lastMove)
            shownPosition = s.position
        }
        binding.board.flipped = s.flipped
        binding.evalBar.flipped = s.flipped
        binding.board.movableSide = s.player
        binding.board.interactive = s.interactive
        binding.board.hintArrow = s.hintArrow
        binding.board.invalidate()

        binding.toolbar.subtitle = getString(
            R.string.play_subtitle, s.skill,
            getString(if (s.player == Side.WHITE) R.string.white else R.string.black).lowercase(),
        )
        binding.toolbar.menu.findItem(R.id.action_eval)?.isChecked = s.showEval
        binding.opponentLabel.text = getString(R.string.opponent_label, s.skill)
        binding.evalBar.isVisible = s.showEval
        binding.evalText.isVisible = s.showEval
        binding.evalBar.setScore(s.score)
        binding.evalText.text = s.score?.label.orEmpty()
        binding.thinking.isVisible = s.thinking
        binding.movesText.text = s.moves.ifEmpty { getString(R.string.no_moves_yet) }
        binding.statusText.text = statusText(s.status)
    }

    /** Devuelve el texto de estado de la partida. */
    private fun statusText(status: PlayStatus): String = when (status) {
        PlayStatus.YourTurn -> getString(R.string.your_turn)
        PlayStatus.YourTurnCheck -> getString(R.string.your_turn_check)
        PlayStatus.Thinking -> getString(R.string.engine_thinking)
        PlayStatus.EngineUnavailable -> getString(R.string.engine_unavailable)
        PlayStatus.Resigned -> getString(R.string.result_resigned)
        is PlayStatus.Over -> resultText(status)
    }

    /** Devuelve el resultado de una partida terminada. */
    private fun resultText(over: PlayStatus.Over): String = when (over.status) {
        GameStatus.CHECKMATE -> getString(if (over.youWin) R.string.result_you_win else R.string.result_engine_wins)
        GameStatus.STALEMATE -> getString(R.string.result_stalemate)
        GameStatus.INSUFFICIENT_MATERIAL -> getString(R.string.result_insufficient)
        GameStatus.FIFTY_MOVES -> getString(R.string.result_fifty)
        GameStatus.THREEFOLD_REPETITION -> getString(R.string.result_repetition)
        GameStatus.ONGOING -> ""
    }

    /** Reacciona a los avisos de una sola vez del ViewModel. */
    private fun onEvent(e: PlayEvent) {
        when (e) {
            is PlayEvent.BestMove -> {
                moveJob?.cancel()
                evalJob?.cancel()
                moveJob = lifecycleScope.launch {
                    runCatching { engine().bestMove(e.fen, e.millis, e.skill) }
                        .onSuccess { vm.onBestMove(e.fen, it) }
                        .onFailure { vm.onEngineFailed() }
                }
            }
            is PlayEvent.Evaluate -> {
                evalJob?.cancel()
                evalJob = lifecycleScope.launch {
                    vm.onEvaluation(e.fen, e.kind, runCatching { engine().evaluate(e.fen, e.millis) }.getOrNull())
                }
            }
            PlayEvent.AskNewGame -> askNewGame()
            is PlayEvent.GameOver -> showGameOver(e.status)
        }
    }

    /** Arranca Stockfish la primera vez que hace falta. */
    private suspend fun engine(): ChessEngine {
        val e = engine ?: EngineFactory.create(this, binding.engineHost).also { engine = it }
        e.start()
        return e
    }

    /** Muestra el resultado al acabar la partida. */
    private fun showGameOver(over: PlayStatus.Over) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.game_over)
            .setMessage(resultText(over))
            .setPositiveButton(R.string.new_game) { _, _ -> askNewGame() }
            .setNegativeButton(R.string.close, null)
            .show()
    }

    /** Pide confirmación antes de abandonar. */
    private fun confirmResign() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.resign)
            .setMessage(R.string.resign_confirm)
            .setPositiveButton(R.string.resign) { _, _ ->
                moveJob?.cancel()
                vm.resign()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    /** Muestra el diálogo para elegir bando y nivel de una partida nueva. */
    private fun askNewGame() {
        val s = vm.state.value
        val b = DialogNewGameBinding.inflate(layoutInflater)
        b.sliderLevel.value = s.skill.toFloat()
        b.levelLabel.text = getString(R.string.engine_level_value, s.skill)
        b.sliderLevel.addOnChangeListener { _, v, _ -> b.levelLabel.text = getString(R.string.engine_level_value, v.toInt()) }
        b.toggleSide.check(if (s.player == Side.WHITE) R.id.btnWhite else R.id.btnBlack)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.new_game)
            .setView(b.root)
            .setPositiveButton(R.string.start) { _, _ ->
                val side = when (b.toggleSide.checkedButtonId) {
                    R.id.btnBlack -> Side.BLACK
                    R.id.btnRandomSide -> if (Math.random() < 0.5) Side.WHITE else Side.BLACK
                    else -> Side.WHITE
                }
                moveJob?.cancel()
                vm.startNew(side, b.sliderLevel.value.toInt())
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    companion object {
        /** Intent para jugar contra el motor desde una posición. */
        fun intent(context: Context, fen: String, side: Side): Intent = Intent(context, PlayActivity::class.java)
            .putExtra(PlayViewModel.KEY_FEN, fen)
            .putExtra(PlayViewModel.KEY_SIDE, if (side == Side.WHITE) "w" else "b")
    }
}
