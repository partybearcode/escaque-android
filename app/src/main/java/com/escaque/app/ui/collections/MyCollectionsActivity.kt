package com.escaque.app.ui.collections

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import com.escaque.api.ApiClient
import com.escaque.app.R
import com.escaque.app.data.CollectionSnapshot
import com.escaque.app.databinding.ActivityMyCollectionsBinding
import com.escaque.app.ui.auth.LoginActivity
import com.escaque.app.ui.auth.RegisterActivity
import com.escaque.app.ui.base.BaseActivity
import com.escaque.app.ui.common.CollectionAdapter
import com.escaque.app.ui.common.CollectionRow
import com.escaque.app.ui.common.message
import com.escaque.app.ui.importpgn.ImportPgnActivity

class MyCollectionsActivity : BaseActivity() {

    private lateinit var binding: ActivityMyCollectionsBinding
    private val vm: MyCollectionsViewModel by viewModels { MyCollectionsViewModel.Factory }

    private val openForResult = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) result.data?.let(::showResult)
    }

    private val adapter = CollectionAdapter { row ->
        if (row is CollectionRow.Item) openForResult.launch(CollectionDetailActivity.intent(this, row.collection.id))
    }

    /** Prepara la lista, los filtros y los botones de crear e importar. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMyCollectionsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setupBottomNav(binding.bottomNav.root, R.id.nav_collections)

        binding.list.layoutManager = LinearLayoutManager(this)
        binding.list.adapter = adapter
        binding.swipe.setOnRefreshListener { vm.load() }
        binding.fabNew.setOnClickListener { openForResult.launch(CollectionFormActivity.newIntent(this)) }
        binding.fabImport.setOnClickListener { startActivity(Intent(this, ImportPgnActivity::class.java)) }
        binding.filters.setOnCheckedStateChangeListener { _, ids ->
            vm.setFilter(
                when (ids.firstOrNull()) {
                    R.id.chipCreated -> MineFilter.CREATED
                    R.id.chipImported -> MineFilter.IMPORTED
                    else -> MineFilter.ALL
                },
            )
        }
        binding.btnLogin.setOnClickListener { startActivity(Intent(this, LoginActivity::class.java)) }
        binding.btnRegister.setOnClickListener { startActivity(Intent(this, RegisterActivity::class.java)) }
        binding.btnRetry.setOnClickListener { vm.load() }

        vm.state.collectWhileStarted(::render)
        vm.events.collectWhileStarted(::onEvent)
    }

    /** Recarga la lista cada vez que se vuelve a la pantalla. */
    override fun onResume() {
        super.onResume()
        binding.bottomNav.root.selectedItemId = R.id.nav_collections
        vm.load()
    }

    /** Pinta la lista, los avisos y los botones según el estado. */
    private fun render(s: MyCollectionsState) {
        binding.swipe.isRefreshing = s.loading
        binding.needAccount.isVisible = s.needsAccount
        binding.fabNew.isVisible = !s.needsAccount && !s.offline
        binding.fabImport.isVisible = binding.fabNew.isVisible
        binding.filters.isVisible = !s.needsAccount && s.all.isNotEmpty()
        binding.offlineBanner.isVisible = s.offline
        binding.errorState.isVisible = s.error != null && !s.needsAccount
        binding.errorText.text = s.error?.message(this)
        binding.emptyText.isVisible = !s.loading && s.error == null && !s.needsAccount && s.rows.isEmpty()
        binding.emptyText.setText(if (s.filter == MineFilter.IMPORTED) R.string.my_empty_imported else R.string.my_empty)
        binding.count.isVisible = s.rows.isNotEmpty()
        binding.count.text = resources.getQuantityString(R.plurals.collection_count, s.rows.size, s.rows.size)
        adapter.boardTheme = s.board.theme
        adapter.submitList(s.rows)
    }

    /** Muestra los avisos que manda el ViewModel. */
    private fun onEvent(e: MyCollectionsEvent) = when (e) {
        MyCollectionsEvent.Restored -> snack(binding.root, getString(R.string.collection_restored))
        is MyCollectionsEvent.Failed -> snack(binding.root, e.error.message(this))
    }

    /** Muestra el aviso con Deshacer al volver del formulario o del detalle. */
    private fun showResult(data: Intent) {
        val name = data.getStringExtra(EXTRA_NAME).orEmpty()
        data.getStringExtra(EXTRA_DELETED_SNAPSHOT)?.let { json ->
            val snapshot = ApiClient.json.decodeFromString(CollectionSnapshot.serializer(), json)
            snack(binding.root, getString(R.string.collection_deleted, name), getString(R.string.undo_action)) { vm.restore(snapshot) }
        }
        if (data.getBooleanExtra(EXTRA_DELETED_FINAL, false)) {
            snack(binding.root, getString(R.string.collection_deleted, name))
        }
        if (data.hasExtra(EXTRA_CREATED_ID)) {
            val id = data.getLongExtra(EXTRA_CREATED_ID, 0)
            snack(binding.root, getString(R.string.collection_created, name), getString(R.string.undo_action)) { vm.undoCreate(id) }
        }
    }

    companion object {
        const val EXTRA_NAME = "nombre"
        const val EXTRA_CREATED_ID = "creada_id"
        const val EXTRA_DELETED_SNAPSHOT = "borrada"
        const val EXTRA_DELETED_FINAL = "borrada_sin_deshacer"
    }
}
