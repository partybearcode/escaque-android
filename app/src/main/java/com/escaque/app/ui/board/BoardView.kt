package com.escaque.app.ui.board

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.escaque.app.R
import com.escaque.app.data.BoardPrefs
import com.escaque.chess.Move
import com.escaque.chess.Piece
import com.escaque.chess.PieceType
import com.escaque.chess.Position
import com.escaque.chess.Side
import com.escaque.chess.Square
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class BoardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyle: Int = 0,
) : View(context, attrs, defStyle) {

    var onMove: ((Move) -> Unit)? = null

    var onPromotion: ((Side, (PieceType) -> Unit) -> Unit)? = null

    var position: Position = Position.startPosition()
        private set

    var flipped = false
        set(value) { field = value; invalidate() }

    var interactive = true

    var movableSide: Side? = null

    var showCoordinates = true
        set(value) { field = value; invalidate() }
    var showLegalMoves = true

    var theme: BoardTheme = BoardTheme.CLUB
        set(value) { field = value; updateThemeColors(); invalidate() }

    var animationsEnabled = true

    var lastMove: Move? = null
        set(value) { field = value; invalidate() }

    var hintArrow: Move? = null
        set(value) { field = value; invalidate() }

    var hintSquare: Int? = null
        set(value) { field = value; invalidate() }

    private val pieces: Map<Piece, Drawable> = PieceDrawables.load(context)

    private var selected: Int? = null
    private var legalTargets: List<Move> = emptyList()
    private var dragging = false
    private var dragX = 0f
    private var dragY = 0f
    private var downSquare: Int? = null
    private var wasSelectedOnDown = false
    private var droppedMove: Pair<Int, Int>? = null

    private var anim: ValueAnimator? = null
    private var animMove: Move? = null
    private var animPiece: Piece? = null
    private var animFraction = 1f

    private var flashSquare: Int? = null
    private var flashColor = 0

    private val lightPaint = Paint()
    private val darkPaint = Paint()
    private val highlightPaint = Paint().apply { color = ContextCompat.getColor(context, R.color.board_last_move) }
    private val selectedPaint = Paint().apply { color = ContextCompat.getColor(context, R.color.board_selected) }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ContextCompat.getColor(context, R.color.board_legal_dot) }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.board_legal_dot)
        style = Paint.Style.STROKE
    }
    private val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ContextCompat.getColor(context, R.color.board_check) }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.board_hint)
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val hintFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ContextCompat.getColor(context, R.color.board_hint) }
    private val flashPaint = Paint()
    private val coordPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = ResourcesCompat.getFont(context, R.font.figtree_bold) ?: Typeface.DEFAULT_BOLD
    }
    private val rect = RectF()
    private val arrowPath = Path()

    init {
        updateThemeColors()
        isClickable = true
        contentDescription = context.getString(R.string.board_description)
    }

    /** Cambia los colores de las casillas según el tema. */
    private fun updateThemeColors() {
        lightPaint.color = ContextCompat.getColor(context, theme.light)
        darkPaint.color = ContextCompat.getColor(context, theme.dark)
    }

    /** Muestra una posición y anima la última jugada si se indica. */
    fun setPosition(pos: Position, animate: Move? = null, last: Move? = animate) {
        anim?.cancel()
        position = pos
        lastMove = last
        clearSelection()
        val dropped = droppedMove
        droppedMove = null
        if (animationsEnabled && animate != null && pos[animate.to] != null && dropped != (animate.from to animate.to)) {
            animMove = animate
            animPiece = pos[animate.to]
            anim = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 180
                interpolator = DecelerateInterpolator()
                addUpdateListener { animFraction = it.animatedValue as Float; invalidate() }
                start()
            }
        } else {
            animMove = null
        }
        invalidate()
    }

    /** Ilumina una casilla un momento (p. ej. en rojo tras un error). */
    fun flash(square: Int, color: Int) {
        flashSquare = square
        flashColor = color
        invalidate()
        postDelayed({ flashSquare = null; invalidate() }, 450)
    }

    /** Quita la pieza seleccionada y sus destinos. */
    fun clearSelection() {
        selected = null
        legalTargets = emptyList()
        dragging = false
        invalidate()
    }

    /** Aplica el tema, las coordenadas, las jugadas legales y las animaciones elegidas en Ajustes. */
    fun usePrefs(prefs: BoardPrefs) {
        theme = prefs.theme
        showCoordinates = prefs.coordinates
        showLegalMoves = prefs.legalMoves
        animationsEnabled = prefs.animations
    }

    /** Hace el tablero cuadrado con el lado más pequeño disponible. */
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = MeasureSpec.getSize(heightMeasureSpec)
        val size = when {
            MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED -> w
            MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED -> h
            else -> min(w, h)
        }
        setMeasuredDimension(size, size)
    }

    private val cell: Float get() = width / 8f

    /** Devuelve la x de la esquina de una casilla. */
    private fun squareLeft(sq: Int): Float = (if (flipped) 7 - Square.file(sq) else Square.file(sq)) * cell
    /** Devuelve la y de la esquina de una casilla. */
    private fun squareTop(sq: Int): Float = (if (flipped) Square.rank(sq) else 7 - Square.rank(sq)) * cell

    /** Devuelve la casilla que hay en un punto de la pantalla. */
    private fun squareAt(x: Float, y: Float): Int? {
        if (x < 0 || y < 0 || x >= width || y >= height) return null
        val col = (x / cell).toInt().coerceIn(0, 7)
        val row = (y / cell).toInt().coerceIn(0, 7)
        val file = if (flipped) 7 - col else col
        val rank = if (flipped) row else 7 - row
        return Square.of(file, rank)
    }

    /** Dibuja casillas, marcas, piezas, flechas y coordenadas. */
    override fun onDraw(canvas: Canvas) {
        val c = cell
        for (sq in 0 until 64) {
            val l = squareLeft(sq)
            val t = squareTop(sq)
            rect.set(l, t, l + c, t + c)
            canvas.drawRect(rect, if (Square.isLight(sq)) lightPaint else darkPaint)
            if (lastMove?.from == sq || lastMove?.to == sq) canvas.drawRect(rect, highlightPaint)
            if (selected == sq || hintSquare == sq) canvas.drawRect(rect, selectedPaint)
            if (flashSquare == sq) {
                flashPaint.color = flashColor
                canvas.drawRect(rect, flashPaint)
            }
        }
        if (showCoordinates) drawCoordinates(canvas)

        if (position.isCheck()) {
            val k = position.kingSquare(position.sideToMove)
            canvas.drawCircle(squareLeft(k) + c / 2, squareTop(k) + c / 2, c * 0.48f, checkPaint)
        }

        for (sq in 0 until 64) {
            val p = position[sq] ?: continue
            if (dragging && sq == selected) continue
            if (animMove != null && animFraction < 1f && sq == animMove!!.to) continue
            drawPiece(canvas, p, squareLeft(sq), squareTop(sq))
        }

        if (showLegalMoves) {
            for (m in legalTargets) {
                val cx = squareLeft(m.to) + c / 2
                val cy = squareTop(m.to) + c / 2
                if (position[m.to] != null) {
                    ringPaint.strokeWidth = c * 0.08f
                    canvas.drawCircle(cx, cy, c * 0.44f, ringPaint)
                } else {
                    canvas.drawCircle(cx, cy, c * 0.15f, dotPaint)
                }
            }
        }

        hintArrow?.let { drawArrow(canvas, it) }

        val am = animMove
        val ap = animPiece
        if (am != null && ap != null && animFraction < 1f) {
            val x = squareLeft(am.from) + (squareLeft(am.to) - squareLeft(am.from)) * animFraction
            val y = squareTop(am.from) + (squareTop(am.to) - squareTop(am.from)) * animFraction
            drawPiece(canvas, ap, x, y)
        }

        val sel = selected
        if (dragging && sel != null) {
            position[sel]?.let { drawPiece(canvas, it, dragX - c * 0.6f, dragY - c * 1.1f, scale = 1.2f) }
        }
    }

    /** Dibuja una pieza en una posición y escala. */
    private fun drawPiece(canvas: Canvas, piece: Piece, left: Float, top: Float, scale: Float = 1f) {
        val d = pieces[piece] ?: return
        val size = cell * scale
        val pad = size * 0.04f
        d.setBounds((left + pad).toInt(), (top + pad).toInt(), (left + size - pad).toInt(), (top + size - pad).toInt())
        d.draw(canvas)
    }

    /** Dibuja los números y las letras del borde. */
    private fun drawCoordinates(canvas: Canvas) {
        val c = cell
        coordPaint.textSize = c * 0.2f
        for (i in 0..7) {
            val rankSq = Square.of(if (flipped) 7 else 0, i)
            coordPaint.color = if (Square.isLight(rankSq)) darkPaint.color else lightPaint.color
            canvas.drawText("${i + 1}", squareLeft(rankSq) + c * 0.05f, squareTop(rankSq) + c * 0.22f, coordPaint)
            val fileSq = Square.of(i, if (flipped) 7 else 0)
            coordPaint.color = if (Square.isLight(fileSq)) darkPaint.color else lightPaint.color
            val letter = ('a' + i).toString()
            canvas.drawText(letter, squareLeft(fileSq) + c * 0.95f - coordPaint.measureText(letter), squareTop(fileSq) + c * 0.95f, coordPaint)
        }
    }

    /** Dibuja la flecha de una jugada. */
    private fun drawArrow(canvas: Canvas, m: Move) {
        val c = cell
        val x1 = squareLeft(m.from) + c / 2
        val y1 = squareTop(m.from) + c / 2
        val x2 = squareLeft(m.to) + c / 2
        val y2 = squareTop(m.to) + c / 2
        val angle = atan2(y2 - y1, x2 - x1)
        val head = c * 0.38f
        val ex = x2 - cos(angle) * head * 0.8f
        val ey = y2 - sin(angle) * head * 0.8f
        hintPaint.strokeWidth = c * 0.16f
        canvas.drawLine(x1, y1, ex, ey, hintPaint)
        arrowPath.reset()
        arrowPath.moveTo(x2, y2)
        arrowPath.lineTo(x2 - cos(angle - 0.5f) * head, y2 - sin(angle - 0.5f) * head)
        arrowPath.lineTo(x2 - cos(angle + 0.5f) * head, y2 - sin(angle + 0.5f) * head)
        arrowPath.close()
        canvas.drawPath(arrowPath, hintFill)
    }

    /** Indica si el usuario puede mover la pieza de una casilla. */
    private fun canMove(sq: Int): Boolean {
        val p = position[sq] ?: return false
        return p.side == position.sideToMove && (movableSide == null || movableSide == p.side)
    }

    /** Gestiona los toques y el arrastre de piezas. */
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!interactive || !isEnabled) return false
        val sq = squareAt(event.x, event.y)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                downSquare = sq
                val sel = selected
                if (sel != null && sq != null && legalTargets.any { it.to == sq }) {
                    tryMove(sel, sq)
                    return true
                }
                if (sq != null && canMove(sq)) {
                    wasSelectedOnDown = sel == sq
                    select(sq)
                    dragging = true
                    dragX = event.x
                    dragY = event.y
                } else {
                    clearSelection()
                }
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> if (dragging) {
                dragX = event.x
                dragY = event.y
                invalidate()
            }
            MotionEvent.ACTION_UP -> {
                val sel = selected
                if (dragging && sel != null) {
                    dragging = false
                    when {
                        sq != null && sq != sel && legalTargets.any { it.to == sq } -> {
                            droppedMove = sel to sq
                            tryMove(sel, sq)
                        }
                        sq == sel && wasSelectedOnDown -> clearSelection()
                        else -> invalidate()
                    }
                }
                performClick()
            }
            MotionEvent.ACTION_CANCEL -> {
                dragging = false
                invalidate()
            }
        }
        return true
    }

    /** Avisa a la accesibilidad del toque. */
    override fun performClick(): Boolean = super.performClick()

    /** Selecciona una pieza y calcula sus destinos. */
    private fun select(sq: Int) {
        selected = sq
        legalTargets = position.legalMovesFrom(sq)
    }

    /** Intenta la jugada y pregunta la coronación si hace falta. */
    private fun tryMove(from: Int, to: Int) {
        val candidates = legalTargets.filter { it.from == from && it.to == to }
        if (candidates.isEmpty()) return
        val side = position.sideToMove
        clearSelection()
        if (candidates.size > 1) {
            val ask = onPromotion
            if (ask == null) onMove?.invoke(candidates.first { it.promotion == PieceType.QUEEN })
            else ask(side) { type -> candidates.firstOrNull { it.promotion == type }?.let { onMove?.invoke(it) } }
        } else {
            onMove?.invoke(candidates.first())
        }
    }

    /** Para la animación al quitar la vista. */
    override fun onDetachedFromWindow() {
        anim?.cancel()
        super.onDetachedFromWindow()
    }
}
