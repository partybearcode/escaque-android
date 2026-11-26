package com.escaque.app.ui.collections

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.viewModels
import androidx.core.view.isVisible
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.escaque.api.dto.PuzzleDto
import com.escaque.api.dto.TemaDto
import com.escaque.app.R
import com.escaque.app.data.BoardPrefs
import com.escaque.app.databinding.ActivityPuzzlePickerBinding
import com.escaque.app.databinding.ItemPickPuzzleBinding
import com.escaque.app.ui.base.BaseActivity
import com.escaque.app.ui.common.Labels
import com.escaque.app.ui.common.message
import com.escaque.chess.Position
import com.escaque.chess.Side
import com.google.android.material.chip.Chip
import com.google.android.material.slider.RangeSlider

class PuzzlePickerActivity : BaseActivity() {

    private lateinit var binding: ActivityPuzzlePickerBinding
    private val vm: PuzzlePickerViewModel by viewModels { PuzzlePickerViewModel.Factory }
    private val adapter = Adapter()
    private var shownThemes: List<TemaDto>? = null

    /** Prepara la lista, los filtros y el botón Añadir. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPuzzlePickerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationOnClickListener { finish() }

        val columns = if (resources.configuration.screenWidthDp >= 600) 4 else 2
        binding.list.layoutManager = GridLayoutManager(this, columns)
        binding.list.adapter = adapter
        binding.list.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            /** Pide más puzzles al llegar al final. */
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                if (!rv.canScrollVertically(1)) vm.loadMore()
            }
        })
        binding.slider.addOnSliderTouchListener(object : RangeSlider.OnSliderTouchListener {
            /** No hace nada al empezar a mover el control. */
            override fun onStartTrackingTouch(slider: RangeSlider) = Unit

            /** Aplica el rango al soltar el control. */
            override fun onStopTrackingTouch(slider: RangeSlider) {
                vm.setRating(slider.values[0].toInt(), slider.values[1].toInt())
            }
        })
        binding.btnAdd.setOnClickListener { vm.addSelected() }

        vm.state.collectWhileStarted { render(it) }
        vm.added.collectWhileStarted {
            setResult(RESULT_OK, Intent().putExtra(EXTRA_ADDED, it))
            finish()
        }
    }

    /** Pinta los filtros, la lista y el botón Añadir. */
    private fun render(s: PickerState) {
        if (s.themes != shownThemes) {
            shownThemes = s.themes
            binding.chips.removeAllViews()
            binding.chips.addView(chip(getString(R.string.filter_all_themes), null, s.theme == null))
            s.themes.forEach { binding.chips.addView(chip(it.nombre, it.codigo, s.theme == it.codigo)) }
        }
        binding.ratingLabel.text = getString(R.string.picker_rating, s.ratingMin, s.ratingMax)
        binding.slider.values = listOf(s.ratingMin.toFloat(), s.ratingMax.toFloat())
        binding.progress.isVisible = s.loading || s.saving
        binding.errorText.isVisible = s.error != null
        binding.errorText.text = s.error?.message(this)
        binding.btnAdd.isEnabled = s.selected.isNotEmpty() && !s.saving
        binding.btnAdd.text = getString(R.string.picker_add, s.selected.size)
        adapter.update(s.puzzles, s.selected, s.board)
    }

    /** Crea un chip de tema. */
    private fun chip(text: String, code: String?, checked: Boolean): Chip =
        (layoutInflater.inflate(R.layout.item_filter_chip, binding.chips, false) as Chip).apply {
            id = View.generateViewId()
            this.text = text
            isChecked = checked
            setOnClickListener { vm.selectTheme(code) }
        }

    private inner class Adapter : RecyclerView.Adapter<Adapter.Holder>() {
        private var items: List<PuzzleDto> = emptyList()
        private var selected: Set<Long> = emptySet()
        private var prefs = BoardPrefs()

        inner class Holder(val b: ItemPickPuzzleBinding) : RecyclerView.ViewHolder(b.root)

        /** Cambia los puzzles mostrados y los marcados. */
        fun update(list: List<PuzzleDto>, sel: Set<Long>, boardPrefs: BoardPrefs) {
            items = list
            selected = sel
            prefs = boardPrefs
            notifyDataSetChanged()
        }

        /** Número de puzzles. */
        override fun getItemCount() = items.size

        /** Crea una tarjeta con su tablero. */
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val b = ItemPickPuzzleBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            b.board.interactive = false
            b.board.showCoordinates = false
            return Holder(b)
        }

        /** Rellena la tarjeta de un puzzle. */
        override fun onBindViewHolder(holder: Holder, position: Int) {
            val p = items[position]
            with(holder.b) {
                val pos = runCatching { Position.fromFen(p.fen) }.getOrNull()
                board.theme = prefs.theme
                board.flipped = pos?.sideToMove == Side.BLACK
                pos?.let { board.setPosition(it) }
                title.text = Labels.themes(this@PuzzlePickerActivity, p)
                meta.text = getString(R.string.puzzle_item_meta, Labels.difficulty(this@PuzzlePickerActivity, p.rating), p.rating)
                check.isChecked = p.id in selected
                root.isChecked = p.id in selected
                root.contentDescription = "${title.text}. ${meta.text}"
                root.setOnClickListener { vm.toggle(p.id) }
            }
        }
    }

    companion object {
        const val EXTRA_ADDED = "anadidos"

        /** Intent para elegir puzzles de una colección. */
        fun intent(context: Context, collectionId: Long): Intent =
            Intent(context, PuzzlePickerActivity::class.java).putExtra(CollectionDetailViewModel.KEY_ID, collectionId)
    }
}
