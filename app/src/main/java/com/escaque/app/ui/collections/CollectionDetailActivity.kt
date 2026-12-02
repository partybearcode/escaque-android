package com.escaque.app.ui.collections

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import androidx.core.view.isVisible
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.escaque.api.ApiClient
import com.escaque.app.R
import com.escaque.app.data.CollectionSnapshot
import com.escaque.app.databinding.ActivityCollectionDetailBinding
import com.escaque.app.databinding.DialogEditItemBinding
import com.escaque.app.ui.base.BaseActivity
import com.escaque.app.ui.common.Labels
import com.escaque.app.ui.common.message
import com.escaque.app.ui.errors.NotFoundActivity
import com.escaque.app.ui.puzzle.PuzzleActivity
import com.escaque.chess.Position
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.io.File

class CollectionDetailActivity : BaseActivity() {

    private lateinit var binding: ActivityCollectionDetailBinding
    private val vm: CollectionDetailViewModel by viewModels { CollectionDetailViewModel.Factory }
    private lateinit var adapter: CollectionPuzzleAdapter
    private lateinit var touchHelper: ItemTouchHelper

    private val collectionId: Long get() = intent.getLongExtra(CollectionDetailViewModel.KEY_ID, 0L)

    private val reloadOnResult = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode != Activity.RESULT_OK) return@registerForActivityResult
        r.data?.getIntExtra(PuzzlePickerActivity.EXTRA_ADDED, 0)?.takeIf { it > 0 }?.let {
            snack(binding.root, resources.getQuantityString(R.plurals.puzzles_added, it, it))
        }
        if (r.data?.getBooleanExtra(EXTRA_EDITED, false) == true) snack(binding.root, getString(R.string.collection_updated))
        vm.load()
    }

    /** Prepara la pantalla y empieza a escuchar al ViewModel. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCollectionDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_edit -> openEdit()
                R.id.action_export -> vm.export()
            }
            true
        }

        adapter = CollectionPuzzleAdapter(vm::play, ::editItem)
        binding.list.layoutManager = LinearLayoutManager(this)
        binding.list.adapter = adapter
        touchHelper = ItemTouchHelper(DragAndSwipe())
        binding.cover.interactive = false
        binding.cover.showCoordinates = false

        binding.btnEdit.setOnClickListener { openEdit() }
        binding.btnDelete.setOnClickListener { confirmDelete() }
        binding.btnAdd.setOnClickListener { reloadOnResult.launch(PuzzlePickerActivity.intent(this, collectionId)) }
        binding.btnStart.setOnClickListener { vm.playNext() }
        binding.btnRetry.setOnClickListener { vm.load() }

        vm.state.collectWhileStarted { render(it) }
        vm.events.collectWhileStarted { onEvent(it) }
        if (savedInstanceState == null) vm.load()
    }

    /** Actualiza los estados al volver de resolver un puzzle. */
    override fun onRestart() {
        super.onRestart()
        vm.refresh()
    }

    /** Pinta la colección y sus puzzles. */
    private fun render(s: DetailState) {
        if (s.notFound) {
            startActivity(Intent(this, NotFoundActivity::class.java))
            finish()
            return
        }
        binding.progress.isVisible = s.loading
        binding.offlineBanner.isVisible = s.offline
        binding.errorState.isVisible = s.error != null && s.collection == null
        binding.errorText.text = s.error?.message(this)
        binding.content.isVisible = s.collection != null

        val c = s.collection ?: return
        binding.toolbar.title = c.nombre
        binding.toolbar.menu.findItem(R.id.action_edit)?.isVisible = s.editable
        binding.toolbar.menu.findItem(R.id.action_export)?.isVisible = s.rows.isNotEmpty()
        binding.name.text = c.nombre
        binding.description.text = c.descripcion
        binding.description.isVisible = !c.descripcion.isNullOrBlank()
        val badge = if (s.onDevice) getString(R.string.collection_on_device) else Labels.visibility(this, c)
        Labels.badge(binding.visibility, badge, if (c.oficial) R.color.gold else R.color.info)
        val fen = c.fenPortada ?: s.rows.firstOrNull()?.item?.puzzle?.fen
        fen?.let { f -> runCatching { Position.fromFen(f) }.getOrNull()?.let { binding.cover.setPosition(it) } }
        binding.cover.theme = s.board.theme

        val total = s.rows.size
        binding.progressText.text = resources.getQuantityString(R.plurals.detail_progress, total, total, s.solved)
        binding.progressBar.max = maxOf(total, 1)
        binding.progressBar.setProgressCompat(s.solved, true)
        binding.btnStart.isEnabled = total > 0
        binding.btnStart.text = if (s.solved in 1 until total) getString(R.string.detail_continue, s.nextIndex + 1)
        else getString(R.string.detail_start)

        binding.ownerActions.isVisible = s.deletable
        binding.btnEdit.isVisible = s.editable
        binding.btnAdd.isVisible = s.editable
        binding.reorderHelp.isVisible = s.editable && total > 1
        binding.puzzlesTitle.text = resources.getQuantityString(R.plurals.puzzle_count, total, total)
        binding.emptyText.isVisible = !s.loading && total == 0

        adapter.boardTheme = s.board.theme
        adapter.editable = s.editable
        touchHelper.attachToRecyclerView(if (s.editable) binding.list else null)
        adapter.submitList(s.rows)
    }

    /** Reacciona a los avisos de una sola vez del ViewModel. */
    private fun onEvent(e: DetailEvent) {
        when (e) {
            is DetailEvent.Deleted -> finishDeleted(e)
            is DetailEvent.Removed -> snack(binding.root, getString(R.string.puzzle_removed), getString(R.string.undo_action)) { vm.undoRemove(e.row) }
            is DetailEvent.Play -> startActivity(PuzzleActivity.collection(this, e.collectionId, e.index))
            is DetailEvent.Share -> share(e.file, e.name)
            is DetailEvent.Failed -> snack(binding.root, e.error.message(this))
        }
    }

    /** Vuelve a Mis colecciones con lo necesario para deshacer el borrado. */
    private fun finishDeleted(e: DetailEvent.Deleted) {
        val data = Intent().putExtra(MyCollectionsActivity.EXTRA_NAME, e.name)
        if (e.snapshot != null) {
            data.putExtra(MyCollectionsActivity.EXTRA_DELETED_SNAPSHOT, ApiClient.json.encodeToString(CollectionSnapshot.serializer(), e.snapshot))
        } else {
            data.putExtra(MyCollectionsActivity.EXTRA_DELETED_FINAL, true)
        }
        setResult(RESULT_OK, data)
        finish()
    }

    /** Abre el menú Compartir de Android con el fichero .pgn. */
    private fun share(file: File, name: String) {
        val uri = FileProvider.getUriForFile(this, "$packageName.ficheros", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("application/x-chess-pgn")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, name)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(Intent.createChooser(send, getString(R.string.export_pgn)))
    }

    /** Abre el formulario para editar la colección. */
    private fun openEdit() {
        val c = vm.state.value.collection ?: return
        reloadOnResult.launch(CollectionFormActivity.editIntent(this, c))
    }

    /** Pide confirmación antes de borrar la colección. */
    private fun confirmDelete() {
        val s = vm.state.value
        val c = s.collection ?: return
        MaterialAlertDialogBuilder(this)
            .setIcon(R.drawable.ic_warning)
            .setTitle(R.string.delete_collection_title)
            .setMessage(
                if (c.importada) getString(R.string.delete_imported_text, c.nombre, c.numPuzzles)
                else getString(R.string.delete_collection_text, c.nombre, s.rows.size),
            )
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ -> vm.delete() }
            .show()
    }

    /** Muestra el diálogo para cambiar la posición y la nota de un puzzle. */
    private fun editItem(row: PuzzleRow) {
        val rows = vm.state.value.rows
        val position = rows.indexOf(row) + 1
        val b = DialogEditItemBinding.inflate(layoutInflater)
        b.layoutOrder.helperText = getString(R.string.field_order_help, rows.size)
        b.inputOrder.setText(position.toString())
        b.inputNote.setText(row.item.nota)
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.edit_item_title, position))
            .setView(b.root)
            .setNegativeButton(R.string.cancel, null)
            .setNeutralButton(R.string.remove_from_collection) { _, _ -> vm.remove(row) }
            .setPositiveButton(R.string.save, null)
            .show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val order = b.inputOrder.text.toString().toIntOrNull()
            if (order == null || order !in 1..rows.size) {
                b.layoutOrder.error = getString(R.string.error_order, rows.size)
                return@setOnClickListener
            }
            vm.editItem(row.item.puzzleId, order, b.inputNote.text.toString().trim().ifEmpty { null })
            dialog.dismiss()
        }
    }

    private inner class DragAndSwipe : ItemTouchHelper.SimpleCallback(
        ItemTouchHelper.UP or ItemTouchHelper.DOWN,
        ItemTouchHelper.START or ItemTouchHelper.END,
    ) {
        private var working: MutableList<PuzzleRow>? = null

        /** Mueve la fila mientras se arrastra. */
        override fun onMove(rv: RecyclerView, from: RecyclerView.ViewHolder, to: RecyclerView.ViewHolder): Boolean {
            val list = working ?: adapter.currentList.toMutableList().also { working = it }
            val a = from.bindingAdapterPosition
            val b = to.bindingAdapterPosition
            list.add(b, list.removeAt(a))
            adapter.notifyItemMoved(a, b)
            return true
        }

        /** Quita el puzzle al deslizar la fila. */
        override fun onSwiped(holder: RecyclerView.ViewHolder, direction: Int) {
            vm.remove(adapter.currentList[holder.bindingAdapterPosition])
        }

        /** Guarda el nuevo orden al soltar la fila. */
        override fun clearView(rv: RecyclerView, holder: RecyclerView.ViewHolder) {
            super.clearView(rv, holder)
            working?.let { vm.reorder(it) }
            working = null
        }
    }

    companion object {
        const val EXTRA_EDITED = "editada"

        /** Intent para abrir el detalle de una colección. */
        fun intent(context: Context, id: Long): Intent =
            Intent(context, CollectionDetailActivity::class.java).putExtra(CollectionDetailViewModel.KEY_ID, id)
    }
}
