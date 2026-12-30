package com.quickcardboard.letterlaunch

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot

/** Captures ink and reports a drawing once the finger has stayed up for a moment. */
class DrawView(context: Context) : View(context) {
    var onDrawing: (List<Stroke>) -> Unit = {}
    var onTap: () -> Unit = {}
    var onHold: () -> Unit = {}

    private val density = resources.displayMetrics.density
    private val slop = 12 * density
    private val strokes = mutableListOf<Stroke>()
    private var current = mutableListOf<Float>()
    private var pointer = -1
    private var moved = false
    private val ink = Path()

    // White ink over a dark edge stays visible on any wallpaper.
    private val edge = pen(Color.argb(140, 0, 0, 0), 9f)
    private val core = pen(Color.WHITE, 5f)

    private val finish = Runnable {
        val drawing = strokes.toList()
        clear()
        onDrawing(drawing)
    }
    private val hold = Runnable {
        clear()
        onHold()
    }

    private fun pen(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = width * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    fun clear() {
        removeCallbacks(finish)
        removeCallbacks(hold)
        strokes.clear()
        current = mutableListOf()
        pointer = -1
        moved = false
        ink.reset()
        invalidate()
    }

    override fun onDetachedFromWindow() {
        clear()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawPath(ink, edge)
        canvas.drawPath(ink, core)
    }

    @SuppressLint("ClickableViewAccessibility") // Drawing has no click equivalent; widget taps do.
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                removeCallbacks(finish)
                pointer = e.getPointerId(0)
                current = mutableListOf(e.x, e.y)
                ink.moveTo(e.x, e.y)
                ink.lineTo(e.x + 0.1f, e.y)
                if (strokes.isEmpty()) postDelayed(hold, HOLD_MS)
            }
            MotionEvent.ACTION_MOVE -> {
                val i = e.findPointerIndex(pointer)
                if (i < 0) return true
                for (h in 0 until e.historySize) add(e.getHistoricalX(i, h), e.getHistoricalY(i, h))
                add(e.getX(i), e.getY(i))
            }
            MotionEvent.ACTION_UP -> {
                if (pointer < 0) return true
                removeCallbacks(hold)
                strokes += current.toFloatArray()
                if (moved) postDelayed(finish, PAUSE_MS) else { clear(); onTap() }
            }
            MotionEvent.ACTION_CANCEL -> clear()
        }
        invalidate()
        return true
    }

    private fun add(x: Float, y: Float) {
        if (hypot(x - current[0], y - current[1]) > slop) {
            moved = true
            removeCallbacks(hold)
        }
        current += x
        current += y
        ink.lineTo(x, y)
    }

    private companion object {
        /** Long enough to lift the finger and start the bar of a T. */
        const val PAUSE_MS = 550L
        const val HOLD_MS = 600L
    }
}
