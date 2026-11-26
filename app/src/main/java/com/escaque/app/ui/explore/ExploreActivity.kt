package com.escaque.app.ui.explore

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.escaque.api.ApiError
import com.escaque.api.dto.Nivel
import com.escaque.api.dto.TemaDto
import com.escaque.app.R
import com.escaque.app.databinding.ActivityExploreBinding
import com.escaque.app.ui.base.BaseActivity
import com.escaque.app.ui.collections.CollectionDetailActivity
import com.escaque.app.ui.common.CollectionAdapter
import com.escaque.app.ui.common.CollectionRow
import com.escaque.app.ui.finales.FinalesActivity
import com.google.android.material.chip.Chip

class ExploreActivity : BaseActivity() {

    private lateinit var binding: ActivityExploreBinding
    private val vm: ExploreViewModel by viewModels { ExploreViewModel.Factory }
    private val adapter = CollectionAdapter(::open)
    private var shownThemes: List<TemaDto>? = null
    private val chipIds = mutableMapOf<String?, Int>()

    /** Prepara la búsqueda, los filtros y la lista con carga por páginas. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityExploreBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setupBottomNav(binding.bottomNav.root, R.id.nav_explore)

        binding.list.layoutManager = LinearLayoutManager(this)
        binding.list.adapter = adapter
        binding.list.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            /** Pide la página siguiente al llegar al final. */
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                if (!rv.canScrollVertically(1)) vm.loadMore()
            }
        })
        binding.swipe.setOnRefreshListener { vm.reload() }
        binding.swipe.setOnChildScrollUpCallback { _, _ -> binding.list.canScrollVertically(-1) }
        binding.inputSearch.doAfterTextChanged { vm.search(it.toString()) }
        binding.difficultyChips.setOnCheckedStateChangeListener { _, ids -> vm.selectDifficulty(difficultyFor(ids.firstOrNull())) }
        binding.btnClearFilters.setOnClickListener {
            binding.inputSearch.setText("")
            vm.clearFilters()
        }
        binding.btnRetry.setOnClickListener { vm.reload() }
        binding.btnRetryOffline.setOnClickListener { vm.reload() }

        vm.state.collectWhileStarted(::render)
    }

    /** Marca Explorar en la barra inferior y relee los ajustes del tablero. */
    override fun onResume() {
        super.onResume()
        binding.bottomNav.root.selectedItemId = R.id.nav_explore
        vm.refreshBoard()
    }

    /** Pinta filtros, lista, vacío, error y sin conexión según el estado. */
    private fun render(s: ExploreState) {
        if (s.themes != shownThemes) buildThemeChips(s.themes)
        binding.chips.check(chipIds[s.theme] ?: R.id.chip_all)
        binding.difficultyChips.check(chipFor(s.difficulty))

        binding.swipe.isRefreshing = s.loading && s.rows.isEmpty()
        binding.offlineBanner.isVisible = s.offline
        binding.offlineHeader.isVisible = s.offline
        adapter.boardTheme = s.board.theme
        adapter.submitList(s.rows)

        val serverError = s.error != null
        binding.errorState.isVisible = serverError
        binding.errorText.text = when (val e = s.error) {
            is ApiError.Server -> getString(R.string.server_error_text, e.code)
            else -> getString(R.string.server_error_text_generic)
        }

        val empty = !s.loading && !serverError && !s.offline && s.rows.isEmpty()
        binding.emptyState.isVisible = empty
        binding.emptyText.text = if (s.query.isBlank()) getString(R.string.explore_empty_text_no_query)
        else getString(R.string.explore_empty_text, s.query)

        binding.count.isVisible = !s.offline && !serverError && !empty
        binding.count.text = resources.getQuantityString(R.plurals.collection_count, s.total.toInt(), s.total.toInt())
        binding.list.isVisible = !serverError && !empty
    }

    /** Abre la colección pulsada. */
    private fun open(row: CollectionRow) {
        when (row) {
            is CollectionRow.Finales -> startActivity(Intent(this, FinalesActivity::class.java))
            is CollectionRow.Item -> startActivity(CollectionDetailActivity.intent(this, row.collection.id))
        }
    }

    /** Crea un chip por cada tema del servidor, más Todos. */
    private fun buildThemeChips(themes: List<TemaDto>) {
        shownThemes = themes
        binding.chips.removeAllViews()
        chipIds.clear()
        chipIds[null] = R.id.chip_all
        binding.chips.addView(themeChip(R.id.chip_all, getString(R.string.filter_all_themes), null))
        themes.forEach {
            val id = View.generateViewId()
            chipIds[it.codigo] = id
            binding.chips.addView(themeChip(id, it.nombre, it.codigo))
        }
    }

    /** Crea un chip de tema. */
    private fun themeChip(id: Int, text: String, code: String?): Chip =
        (layoutInflater.inflate(R.layout.item_filter_chip, binding.chips, false) as Chip).apply {
            this.id = id
            this.text = text
            setOnClickListener { vm.selectTheme(code) }
        }

    /** Dificultad que corresponde a un chip. */
    private fun difficultyFor(chipId: Int?): Nivel? = when (chipId) {
        R.id.chipEasy -> Nivel.FACIL
        R.id.chipMedium -> Nivel.MEDIA
        R.id.chipHard -> Nivel.DIFICIL
        else -> null
    }

    /** Chip que corresponde a una dificultad. */
    private fun chipFor(level: Nivel?): Int = when (level) {
        Nivel.FACIL -> R.id.chipEasy
        Nivel.MEDIA -> R.id.chipMedium
        Nivel.DIFICIL -> R.id.chipHard
        null -> R.id.chipAnyLevel
    }
}
