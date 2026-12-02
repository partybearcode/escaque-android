package com.escaque.app.ui.common

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.escaque.api.dto.ColeccionDto
import com.escaque.app.R
import com.escaque.app.data.local.DeviceCollectionStore
import com.escaque.app.databinding.ItemCollectionBinding
import com.escaque.app.ui.board.BoardTheme
import com.escaque.chess.Position

sealed interface CollectionRow {
    val key: Long

    data class Item(val collection: ColeccionDto, val savedOffline: Boolean = false) : CollectionRow {
        override val key: Long get() = collection.id
        val onDevice: Boolean get() = DeviceCollectionStore.isDeviceId(collection.id)
    }

    data class Finales(val total: Int, val solved: Int) : CollectionRow {
        override val key: Long get() = FINALES_KEY
    }

    companion object {
        const val FINALES_KEY = -1L
        const val FINALES_FEN = "8/8/8/4k3/8/8/4P3/4K3 w - - 0 1"
    }
}

object CollectionViews {

    /** Rellena una tarjeta de colección (también se usa en el Inicio). */
    fun bind(b: ItemCollectionBinding, row: CollectionRow, theme: BoardTheme, onClick: (CollectionRow) -> Unit) {
        val ctx = b.root.context
        when (row) {
            is CollectionRow.Item -> {
                val c = row.collection
                val visibility = Labels.visibility(ctx, c)
                val extra = when {
                    row.savedOffline -> ctx.getString(R.string.offline_saved)
                    row.onDevice -> ctx.getString(R.string.collection_on_device)
                    c.importada -> ctx.getString(R.string.collection_meta_imported, visibility)
                    else -> visibility
                }
                val difficulty = c.dificultad?.let { ", " + Labels.nivel(ctx, it).lowercase() }.orEmpty()
                b.name.text = c.nombre
                b.meta.text = ctx.resources.getQuantityString(R.plurals.collection_meta, c.numPuzzles, c.numPuzzles, extra + difficulty)
                Labels.badge(b.badge, visibility, if (c.oficial) R.color.gold else if (c.publica) R.color.info else R.color.text_muted)
                b.progress.text = Labels.progress(ctx, c.numPuzzles, c.resueltos ?: 0)
                showBoard(b, c.fenPortada, theme)
            }
            is CollectionRow.Finales -> {
                b.name.setText(R.string.local_collection_name)
                b.meta.text = ctx.resources.getQuantityString(R.plurals.collection_meta, row.total, row.total, ctx.getString(R.string.collection_offline_ready))
                Labels.badge(b.badge, ctx.getString(R.string.collection_official), R.color.gold)
                b.progress.text = Labels.progress(ctx, row.total, row.solved)
                showBoard(b, CollectionRow.FINALES_FEN, theme)
            }
        }
        b.card.contentDescription = "${b.name.text}. ${b.meta.text}. ${b.progress.text}"
        b.card.setOnClickListener { onClick(row) }
    }

    /** Dibuja la miniatura del tablero con la posición de portada. */
    private fun showBoard(b: ItemCollectionBinding, fen: String?, theme: BoardTheme) {
        b.thumb.interactive = false
        b.thumb.showCoordinates = false
        b.thumb.theme = theme
        b.thumb.setPosition(fen?.let { runCatching { Position.fromFen(it) }.getOrNull() } ?: Position.startPosition())
    }
}

class CollectionAdapter(private val onClick: (CollectionRow) -> Unit) :
    ListAdapter<CollectionRow, CollectionAdapter.Holder>(DIFF) {

    var boardTheme: BoardTheme = BoardTheme.CLUB
        set(value) {
            if (field == value) return
            field = value
            notifyItemRangeChanged(0, itemCount)
        }

    class Holder(val binding: ItemCollectionBinding) : RecyclerView.ViewHolder(binding.root)

    /** Crea la vista de una tarjeta. */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemCollectionBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    /** Rellena la tarjeta de la posición indicada. */
    override fun onBindViewHolder(holder: Holder, position: Int) =
        CollectionViews.bind(holder.binding, getItem(position), boardTheme, onClick)

    private companion object {
        val DIFF = object : DiffUtil.ItemCallback<CollectionRow>() {
            /** Dos filas son la misma colección si tienen la misma clave. */
            override fun areItemsTheSame(a: CollectionRow, b: CollectionRow) = a.key == b.key

            /** Dos filas se pintan igual si sus datos coinciden. */
            override fun areContentsTheSame(a: CollectionRow, b: CollectionRow) = a == b
        }
    }
}
