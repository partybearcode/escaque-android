package com.escaque.app.ui.finales

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.escaque.app.R
import com.escaque.app.data.local.PuzzleStatus
import com.escaque.app.databinding.ItemPuzzleBinding
import com.escaque.app.ui.board.BoardTheme
import com.escaque.app.ui.common.ChessUi
import com.escaque.chess.Goal
import com.escaque.chess.Puzzle
import com.escaque.chess.Side

class FinalesAdapter(
    private val onClick: (Puzzle) -> Unit,
) : ListAdapter<FinalItem, FinalesAdapter.Holder>(DIFF) {

    var boardTheme = BoardTheme.CLUB

    class Holder(val binding: ItemPuzzleBinding) : RecyclerView.ViewHolder(binding.root)

    /** Crea una casilla de la rejilla con su miniatura. */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val b = ItemPuzzleBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        b.board.interactive = false
        b.board.showCoordinates = false
        return Holder(b)
    }

    /** Rellena la casilla con la posición, el objetivo y el estado. */
    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = getItem(position)
        val p = item.puzzle
        val ctx = holder.itemView.context
        with(holder.binding) {
            board.theme = boardTheme
            board.flipped = p.player == Side.BLACK
            board.setPosition(p.start)
            number.text = ctx.getString(R.string.number_short, p.number)
            goal.text = ctx.getString(if (p.goal == Goal.WIN) R.string.goal_short_win else R.string.goal_short_draw)
            difficulty.text = ctx.getString(R.string.difficulty_kind, p.difficulty, ChessUi.kindLabel(ctx, p))
            val color = when (item.status) {
                PuzzleStatus.NEW -> R.color.status_new
                PuzzleStatus.SOLVED -> R.color.status_solved
                PuzzleStatus.FAILED -> R.color.status_failed
            }
            statusDot.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, color))
            root.contentDescription = "${ChessUi.title(ctx, p)}. ${ChessUi.goalText(ctx, p)}"
            root.setOnClickListener { onClick(p) }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<FinalItem>() {
            /** Compara por id del puzzle. */
            override fun areItemsTheSame(a: FinalItem, b: FinalItem) = a.puzzle.id == b.puzzle.id

            /** Compara el estado. */
            override fun areContentsTheSame(a: FinalItem, b: FinalItem) = a.status == b.status
        }
    }
}
