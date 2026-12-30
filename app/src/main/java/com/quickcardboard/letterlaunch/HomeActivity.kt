package com.quickcardboard.letterlaunch

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Rect
import android.os.Bundle

/** The home screen: wallpaper and nothing else. Draw to open apps, hold for the menu. */
class HomeActivity : Activity() {
    private lateinit var pad: SearchPad

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        @Suppress("DEPRECATION") // The replacement needs Android 11.
        window.decorView.systemUiVisibility = android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        pad = SearchPad(this).apply {
            onHold = ::menu
            // Home has nowhere to go back to, so letters can start right at the sides.
            addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                v.systemGestureExclusionRects = listOf(Rect(0, 0, v.width, v.height))
            }
        }
        setContentView(pad)
    }

    override fun onResume() {
        super.onResume()
        Apps.refresh(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        pad.clear()
    }

    @Deprecated("Back does nothing on a home screen")
    override fun onBackPressed() = pad.clear()

    private fun menu() {
        val items = listOf(R.string.menu_apps, R.string.menu_settings, R.string.menu_wallpaper)
        AlertDialog.Builder(this).setItems(items.map(::getString).toTypedArray()) { _, i ->
            when (i) {
                0 -> Apps.pick(this, getString(R.string.menu_apps)) { Apps.open(this, it.component) }
                1 -> startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                else -> startActivity(Intent.createChooser(
                    Intent(Intent.ACTION_SET_WALLPAPER), getString(R.string.menu_wallpaper)))
            }
        }.show()
    }
}
