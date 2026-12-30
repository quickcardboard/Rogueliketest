package com.quickcardboard.letterlaunch

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.TextView

/** The see-through full-screen pad, for using the widget without the overlay. */
class DrawActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        Apps.refresh(this)
        val hint = TextView(this).apply {
            setText(R.string.draw_hint)
            setTextColor(0xCCFFFFFF.toInt())
            textSize = 18f
            gravity = Gravity.CENTER
        }
        val pad = SearchPad(this).apply {
            onOpened = ::finish
            onTap = ::finish
            onHold = ::finish
        }
        setContentView(FrameLayout(this).apply {
            addView(hint, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER))
            addView(pad, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        })
    }
}
