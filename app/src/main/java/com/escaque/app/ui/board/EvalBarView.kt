package com.escaque.app.ui.board

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import com.escaque.chess.Score
import kotlin.math.exp

class EvalBarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    var flipped = false
        set(value) { field = value; invalidate() }

    private var whiteShare = 0.5f
    private var animator: ValueAnimator? = null

    private val white = Paint().apply { color = Color.parseColor("#F2EFE6") }
    private val black = Paint().apply { color = Color.parseColor("#1B1B1B") }
    private val mid = Paint().apply { color = Color.parseColor("#E3B341"); strokeWidth = 3f }
    private val rect = RectF()

    /** Cambia la evaluación mostrada. */
    fun setScore(score: Score?) {
        val target = if (score == null) 0.5f else (1.0 / (1.0 + exp(-score.pawns / 2.5))).toFloat()
        animator?.cancel()
        animator = ValueAnimator.ofFloat(whiteShare, target).apply {
            duration = 300
            addUpdateListener { whiteShare = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    /** Dibuja la parte blanca y la negra de la barra. */
    override fun onDraw(canvas: Canvas) {
        val h = height.toFloat()
        val w = width.toFloat()
        val whiteH = h * whiteShare
        if (flipped) {
            rect.set(0f, 0f, w, whiteH); canvas.drawRect(rect, white)
            rect.set(0f, whiteH, w, h); canvas.drawRect(rect, black)
        } else {
            rect.set(0f, 0f, w, h - whiteH); canvas.drawRect(rect, black)
            rect.set(0f, h - whiteH, w, h); canvas.drawRect(rect, white)
        }
        canvas.drawLine(0f, h / 2, w, h / 2, mid)
    }

    /** Para la animación al quitar la vista. */
    override fun onDetachedFromWindow() {
        animator?.cancel()
        super.onDetachedFromWindow()
    }
}
