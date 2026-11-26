package com.escaque.app.ui.finales

import android.os.Bundle
import androidx.activity.viewModels
import androidx.core.view.isVisible
import androidx.recyclerview.widget.GridLayoutManager
import com.escaque.app.R
import com.escaque.app.data.local.PuzzleFilter
import com.escaque.app.databinding.ActivityFinalesBinding
import com.escaque.app.ui.base.BaseActivity
import com.escaque.app.ui.puzzle.PuzzleActivity
import com.escaque.chess.Goal
import com.escaque.chess.PuzzleKind

class FinalesActivity : BaseActivity() {

    private lateinit var binding: ActivityFinalesBinding
    private val viewModel: FinalesViewModel by viewModels { FinalesViewModel.Factory }

    /** Prepara la rejilla y los filtros. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityFinalesBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationOnClickListener { finish() }

        restoreControls(viewModel.filter.value)

        val adapter = FinalesAdapter { puzzle ->
            startActivity(PuzzleActivity.local(this, puzzle.id))
        }
        val columns = if (resources.configuration.screenWidthDp >= 600) 5 else 3
        binding.list.layoutManager = GridLayoutManager(this, columns)
        binding.list.adapter = adapter

        binding.chipsKind.setOnCheckedStateChangeListener { _, ids -> updateKind(ids.firstOrNull()) }
        binding.sliderDifficulty.addOnChangeListener { slider, _, fromUser ->
            if (fromUser) viewModel.setFilter(
                viewModel.filter.value.copy(
                    minDifficulty = slider.values[0].toInt(),
                    maxDifficulty = slider.values[1].toInt(),
                ),
            )
        }
        binding.switchPending.setOnCheckedChangeListener { _, checked ->
            viewModel.setFilter(viewModel.filter.value.copy(onlyPending = checked))
        }

        viewModel.items.collectWhileStarted { list ->
            binding.loading.isVisible = list == null
            if (list == null) return@collectWhileStarted
            adapter.submitList(list)
            binding.count.text = resources.getQuantityString(R.plurals.puzzle_count, list.size, list.size)
        }
        viewModel.board.collectWhileStarted {
            if (adapter.boardTheme != it.theme) {
                adapter.boardTheme = it.theme
                adapter.notifyDataSetChanged()
            }
        }
    }

    /** Aplica el chip de tipo elegido. */
    private fun updateKind(chipId: Int?) {
        val f = viewModel.filter.value
        viewModel.setFilter(
            when (chipId) {
                R.id.chipStudies -> f.copy(kind = PuzzleKind.STUDY, goal = null)
                R.id.chipExercises -> f.copy(kind = PuzzleKind.EXERCISE, goal = null)
                R.id.chipWin -> f.copy(kind = null, goal = Goal.WIN)
                R.id.chipDraw -> f.copy(kind = null, goal = Goal.DRAW)
                else -> f.copy(kind = null, goal = null)
            },
        )
    }

    /** Deja los controles como estaba el filtro. */
    private fun restoreControls(f: PuzzleFilter) {
        val chip = when {
            f.kind == PuzzleKind.STUDY -> R.id.chipStudies
            f.kind == PuzzleKind.EXERCISE -> R.id.chipExercises
            f.goal == Goal.WIN -> R.id.chipWin
            f.goal == Goal.DRAW -> R.id.chipDraw
            else -> R.id.chipAll
        }
        binding.chipsKind.check(chip)
        binding.sliderDifficulty.values = listOf(f.minDifficulty.toFloat(), f.maxDifficulty.toFloat())
        binding.switchPending.isChecked = f.onlyPending
    }

    /** Aplica los cambios de Ajustes al volver a la pantalla. */
    override fun onResume() {
        super.onResume()
        viewModel.refreshBoard()
    }
}
