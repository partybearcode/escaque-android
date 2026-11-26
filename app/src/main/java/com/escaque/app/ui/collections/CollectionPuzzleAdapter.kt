package com.escaque.app.ui.collections

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.escaque.app.R
import com.escaque.app.data.local.PuzzleStatus
import com.escaque.app.databinding.ItemCollectionPuzzleBinding
import com.escaque.app.ui.board.BoardTheme
import com.escaque.app.ui.common.Labels
import com.escaque.chess.Position
import com.escaque.chess.Side

class CollectionPuzzleAdapter(
    private val onClick: (index: Int) -> Unit,
    private val onLongClick: (PuzzleRow) -> Unit,
) : ListAdapter<PuzzleRow, CollectionPuzzleAdapter.Holder>(DIFF) {

    var editable = false
    var boardTheme = BoardTheme.CLUB

    class Holder(val binding: ItemCollectionPuzzleBinding) : RecyclerView.ViewHolder(binding.root)

    /** Crea una fila con su miniatura del tablero. */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val b = ItemCollectionPuzzleBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        b.thumb.interactive = false
        b.thumb.showCoordinates = false
        return Holder(b)
    }

    /** Rellena la fila con la posición, los temas, el rating, la nota y el estado. */
    override fun onBindViewHolder(holder: Holder, position: Int) {
        val row = getItem(position)
        val p = row.item.puzzle
        val ctx = holder.itemView.context
        with(holder.binding) {
            val start = runCatching { Position.fromFen(p.fen) }.getOrNull()
            thumb.theme = boardTheme
            thumb.flipped = start?.sideToMove == Side.BLACK
            if (start != null) thumb.setPosition(start)
            title.text = ctx.getString(R.string.puzzle_item_title, position + 1)
            meta.text = ctx.getString(R.string.puzzle_item_meta, Labels.themes(ctx, p), p.rating)
            note.isVisible = !row.item.nota.isNullOrBlank()
            note.text = row.item.nota
            val (text, color) = when (row.status) {
                PuzzleStatus.SOLVED -> R.string.status_solved to R.color.success
                PuzzleStatus.FAILED -> R.string.status_failed to R.color.error
                PuzzleStatus.NEW -> R.string.status_new to R.color.info
            }
            Labels.badge(status, ctx.getString(text), color)
            dragHandle.isVisible = editable
            root.contentDescription = "${title.text}. ${meta.text}. ${status.text}"
            root.setOnClickListener { onClick(holder.bindingAdapterPosition) }
            root.setOnLongClickListener {
                if (editable) onLongClick(row)
                editable
            }
        }
    }

    private companion object {
        val DIFF = object : DiffUtil.ItemCallback<PuzzleRow>() {
            /** Compara por id de puzzle. */
            override fun areItemsTheSame(a: PuzzleRow, b: PuzzleRow) = a.item.puzzleId == b.item.puzzleId

            /** Compara todo el contenido de la fila. */
            override fun areContentsTheSame(a: PuzzleRow, b: PuzzleRow) = a == b
        }
    }
}
