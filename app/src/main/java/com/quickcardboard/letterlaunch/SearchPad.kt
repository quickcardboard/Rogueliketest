package com.quickcardboard.letterlaunch

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.text.TextPaint
import android.text.TextUtils
import java.util.concurrent.Executors

/** Searches apps as you draw, lists them at the top, and opens the first once you stop. */
@SuppressLint("ViewConstructor")
class SearchPad(context: Context) : InkView(context) {
    /** Called after an app opens. */
    var onOpened: () -> Unit = {}

    private val store = Store.get(context)
    private val worker = Executors.newSingleThreadExecutor()
    private var recognizer: Recognizer? = null
    private var search: Search? = null

    private var results: List<SearchApp> = emptyList()
    private var searched = false
    private val icons = HashMap<String, Drawable?>()

    /** Counts changes to the ink, so late answers to old ink are dropped. */
    private var version = 0
    private var busy = false
    private var next: (() -> Unit)? = null
    private var openWhenReady = false

    private val row = context.dp(56)
    private val margin = context.dp(16)
    private var topInset = 0
    private val shade = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(150, 0, 0, 0) }
    private val label = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }

    override val pauseMs get() = store.waitMs.toLong()

    init {
        onDrawing = { openTop() }
        setOnApplyWindowInsetsListener { _, insets ->
            @Suppress("DEPRECATION") // The replacement needs Android 11.
            topInset = insets.systemWindowInsetTop
            insets
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        requestApplyInsets()
    }

    override fun onInk(strokes: List<Stroke>, unfinished: Boolean) {
        // A new drawing began before the last one could open its app, so let that one go.
        if (openWhenReady) reset()
        val asked = ++version
        val finder = store.recognizer.let { r ->
            search?.takeIf { recognizer === r } ?: Search(r).also { recognizer = r; search = it }
        }
        val apps = Apps.all
        val assigned = store.assigned()
        // Only the newest request waits its turn; a finger moves faster than anyone can read.
        next = {
            busy = true
            worker.execute {
                val found = finder.find(strokes, apps, assigned, unfinished)
                post {
                    busy = false
                    if (asked >= shownFrom) {
                        results = found
                        searched = true
                        invalidate()
                    }
                    if (openWhenReady && asked == version) openTop() else runNext()
                }
            }
        }
        if (!busy) runNext()
    }

    /** Answers about ink from before this were asked for a drawing that has been cleared. */
    private var shownFrom = 0

    private fun runNext() {
        val job = next ?: return
        next = null
        job()
    }

    /** The finger has been up long enough. The search may still be catching up. */
    private fun openTop() {
        if (busy || next != null) {
            openWhenReady = true
            return
        }
        results.firstOrNull()?.let(::open)
        reset()
    }

    private fun open(app: SearchApp) {
        if (Apps.open(context, app.component)) onOpened()
    }

    override fun clear() {
        super.clear()
        // While waiting for the search to finish, its result still has to be opened.
        if (!openWhenReady) reset()
    }

    private fun reset() {
        openWhenReady = false
        next = null
        results = emptyList()
        searched = false
        shownFrom = ++version
        search?.let { s -> worker.execute(s::reset) }
        invalidate()
    }

    override fun onDot(x: Float, y: Float): Boolean {
        val i = ((y - listTop()) / row).toInt()
        if (y >= listTop() && i < visibleRows()) {
            open(results[i])
            return false
        }
        return super.onDot(x, y)
    }

    private fun listTop() = topInset + margin / 2
    private fun visibleRows() = minOf(results.size, MAX_ROWS, maxOf(1, height * 2 / 5 / row))

    override fun onDraw(canvas: Canvas) {
        if (results.isNotEmpty() || searched) drawResults(canvas)
        super.onDraw(canvas)
    }

    private fun drawResults(canvas: Canvas) {
        val top = listTop().toFloat()
        val rows = visibleRows()
        val left = margin / 2f
        val right = width - margin / 2f
        val round = context.dp(20).toFloat()
        canvas.drawRoundRect(RectF(left, top, right, top + maxOf(1, rows) * row), round, round, shade)
        if (rows == 0) {
            drawLabel(canvas, context.getString(R.string.no_match), left + margin, top, right, first = false)
            return
        }
        // The app that is about to open stands out.
        shade.alpha = 110
        canvas.drawRoundRect(RectF(left, top, right, top + row), round, round, shade)
        shade.alpha = 150
        val size = context.dp(36)
        for (i in 0 until rows) {
            val y = top + i * row
            val x = (left + margin).toInt()
            icons.getOrPut(results[i].component) { Apps.icon(context, results[i].component) }?.run {
                val inset = (row - size) / 2
                setBounds(x, y.toInt() + inset, x + size, y.toInt() + inset + size)
                draw(canvas)
            }
            drawLabel(canvas, results[i].label, x + size + margin.toFloat(), y, right, first = i == 0)
        }
    }

    private fun drawLabel(canvas: Canvas, text: String, x: Float, y: Float, right: Float, first: Boolean) {
        label.textSize = (if (first) 20 else 16) * resources.displayMetrics.scaledDensity
        label.isFakeBoldText = first
        val fitted = TextUtils.ellipsize(text, label, right - x - margin, TextUtils.TruncateAt.END)
        canvas.drawText(fitted.toString(), x, y + row / 2f - (label.ascent() + label.descent()) / 2, label)
    }

    private companion object { const val MAX_ROWS = 5 }
}
