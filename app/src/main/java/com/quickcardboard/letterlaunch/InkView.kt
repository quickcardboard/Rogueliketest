package com.quickcardboard.letterlaunch

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot

/** Captures ink and reports a drawing once the finger has stayed up for [pauseMs]. */
@SuppressLint("ViewConstructor")
open class InkView(context: Context) : View(context) {
    var onDrawing: (List<Stroke>) -> Unit = {}
    var onTap: () -> Unit = {}
    var onHold: () -> Unit = {}
    protected open val pauseMs get() = 600L

    private val density = resources.displayMetrics.density
    private val slop = 12 * density
    private val done = mutableListOf<Stroke>()
    private var current = mutableListOf<Float>()
    private var pointer = -1
    private var moved = false
    private val oldInk = Path()
    private val newInk = Path()

    // White ink over a dark edge stays visible on any wallpaper.
    private val edge = pen(Color.BLACK, 9f)
    private val core = pen(Color.WHITE, 5f)

    private val finish = Runnable { onDrawing(done.toList()); clear() }
    private val hold = Runnable { clear(); performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); onHold() }

    /** The ink changed. [unfinished] while the last stroke is still being drawn. */
    protected open fun onInk(strokes: List<Stroke>, unfinished: Boolean) = Unit

    /** A touch that didn't move, at [x], [y], with ink on screen. True to keep the drawing. */
    protected open fun onDot(x: Float, y: Float): Boolean = nearInk(x, y)

    private fun pen(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = width * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    open fun clear() {
        removeCallbacks(finish)
        removeCallbacks(hold)
        done.clear()
        current = mutableListOf()
        pointer = -1
        moved = false
        oldInk.reset()
        newInk.reset()
        invalidate()
    }

    override fun onDetachedFromWindow() {
        clear()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        // Letters are usually drawn on top of each other, so earlier strokes fade back.
        for ((path, strength) in listOf(oldInk to 0.35f, newInk to 1f)) {
            edge.alpha = (140 * strength).toInt()
            core.alpha = (255 * strength).toInt()
            canvas.drawPath(path, edge)
            canvas.drawPath(path, core)
        }
    }

    @SuppressLint("ClickableViewAccessibility") // Drawing has no click equivalent.
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                removeCallbacks(finish)
                pointer = e.getPointerId(0)
                current = mutableListOf(e.x, e.y)
                moved = false
                if (done.isEmpty()) postDelayed(hold, HOLD_MS)
            }
            MotionEvent.ACTION_MOVE -> {
                val i = e.findPointerIndex(pointer)
                if (i < 0) return true
                for (h in 0 until e.historySize) add(e.getHistoricalX(i, h), e.getHistoricalY(i, h))
                add(e.getX(i), e.getY(i))
                if (moved) onInk(done + current.toFloatArray(), unfinished = true)
            }
            MotionEvent.ACTION_UP -> {
                if (pointer < 0) return true
                pointer = -1
                removeCallbacks(hold)
                if (moved) {
                    done += current.toFloatArray()
                    onInk(done.toList(), unfinished = false)
                    postDelayed(finish, pauseMs)
                } else if (done.isEmpty()) {
                    clear()
                    onTap()
                } else if (onDot(current[0], current[1])) {
                    postDelayed(finish, pauseMs)
                } else clear()
            }
            MotionEvent.ACTION_CANCEL -> clear()
        }
        invalidate()
        return true
    }

    /** Close enough to be the dot of an i or j rather than a tap somewhere else. */
    private fun nearInk(x: Float, y: Float): Boolean {
        val s = done.last()
        val reach = 60 * density
        return (s.indices step 2).any { hypot(s[it] - x, s[it + 1] - y) < reach }
    }

    private fun add(x: Float, y: Float) {
        if (!moved && hypot(x - current[0], y - current[1]) > slop) {
            moved = true
            removeCallbacks(hold)
            oldInk.addPath(newInk)
            newInk.reset()
            newInk.moveTo(current[0], current[1])
            for (i in 2 until current.size step 2) newInk.lineTo(current[i], current[i + 1])
        }
        current += x
        current += y
        if (moved) newInk.lineTo(x, y)
    }

    private companion object { const val HOLD_MS = 600L }
}
