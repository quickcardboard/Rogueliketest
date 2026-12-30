package com.quickcardboard.letterlaunch

import android.app.Activity
import android.app.AlertDialog
import android.app.role.RoleManager
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.accessibility.AccessibilityManager
import android.accessibilityservice.AccessibilityServiceInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.util.UUID

/** Setup and assignments. */
class MainActivity : Activity() {
    private val store by lazy { Store.get(this) }
    private lateinit var list: LinearLayout

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(32))
        }
        setContentView(ScrollView(this).apply { fitsSystemWindows = true; addView(list) })
    }

    override fun onResume() {
        super.onResume()
        // Left behind when someone backs out before drawing a new gesture.
        store.customKeys().filterNot(store::hasSamples).forEach(store::delete)
        render()
    }

    private fun render() {
        list.removeAllViews()
        text(R.string.app_name, 28f)
        text(R.string.intro)
        button(if (isHome()) R.string.home_change else R.string.home_set, ::chooseHome)
        button(if (Apps.canSeeUsage(this)) R.string.usage_on else R.string.usage_off, ::explainUsage)
        waitSlider()

        heading(R.string.widget)
        val hasWidget = AppWidgetManager.getInstance(this).getAppWidgetIds(PadWidget.component(this)).isNotEmpty()
        button(if (hasWidget) R.string.add_another else R.string.add_widget, ::addWidget)
        button(R.string.try_pad) { startActivity(Intent(this, DrawActivity::class.java)) }

        heading(R.string.direct)
        text(if (directOn()) R.string.direct_on else R.string.direct_off)
        button(if (directOn()) R.string.direct_settings else R.string.direct_enable, ::explainDirect)

        list.addView(Switch(this).apply {
            setText(R.string.outline)
            textSize = 16f
            setPadding(0, dp(16), 0, dp(8))
            isChecked = store.showOutline
            setOnCheckedChangeListener { _, on -> store.showOutline = on; PadWidget.refresh(this@MainActivity) }
        })

        heading(R.string.gestures)
        store.customKeys().forEach(::row)
        button(R.string.add_gesture, ::addGesture)
        heading(R.string.swipes)
        Keys.SWIPES.forEach(::row)
        heading(R.string.letters)
        text(R.string.letters_note)
        Keys.LETTERS.forEach(::row)
    }

    private fun waitSlider() {
        val label = text(R.string.wait)
        fun show() { label.text = getString(R.string.wait, store.waitMs / 1000f) }
        show()
        list.addView(SeekBar(this).apply {
            max = 15
            progress = store.waitMs / 100
            setPadding(dp(16), dp(8), dp(16), dp(8))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar, value: Int, byUser: Boolean) {
                    if (byUser) { store.waitMs = value * 100; show() }
                }
                override fun onStartTrackingTouch(bar: SeekBar) = Unit
                override fun onStopTrackingTouch(bar: SeekBar) = Unit
            })
        })
    }

    private fun isHome() = getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)

    private fun chooseHome() {
        if (isHome()) startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        else startActivityForResult(getSystemService(RoleManager::class.java)
            .createRequestRoleIntent(RoleManager.ROLE_HOME), 2)
    }

    private fun explainUsage() {
        AlertDialog.Builder(this).setTitle(R.string.usage_title).setMessage(R.string.usage_why)
            .setPositiveButton(R.string.open_settings) { _, _ ->
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
            .setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun text(id: Int, size: Float = 15f) = TextView(this).apply {
        setText(id)
        textSize = size
        setPadding(0, dp(4), 0, dp(8))
        list.addView(this)
    }

    private fun heading(id: Int) = text(id, 19f).apply {
        setTypeface(null, Typeface.BOLD)
        setPadding(0, dp(24), 0, dp(4))
        isAccessibilityHeading = true
    }

    private fun button(id: Int, action: () -> Unit) =
        list.addView(Button(this).apply { setText(id); setOnClickListener { action() } })

    private fun row(key: String) {
        val app = store.appFor(key)
        list.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(52)
            val ripple = obtainStyledAttributes(intArrayOf(android.R.attr.selectableItemBackground))
            background = ripple.getDrawable(0)
            ripple.recycle()
            setOnClickListener { edit(key) }
            addView(TextView(context).apply { text = store.label(key); textSize = 18f },
                LinearLayout.LayoutParams(0, -2, 1f))
            addView(TextView(context).apply {
                text = if (app == null) getString(R.string.none) else Apps.label(context, app) ?: getString(R.string.gone)
                textSize = 15f
                alpha = if (app == null) 0.5f else 1f
            })
        })
    }

    private fun edit(key: String) {
        val actions = buildList {
            add(R.string.choose_app to { chooseApp(key) })
            if (store.appFor(key) != null) add(R.string.clear_app to { store.assign(key, null); render() })
            if (key !in Keys.SWIPES) add(R.string.teach to { teach(key) })
            if (Keys.isCustom(key)) add(R.string.delete to { store.delete(key); render() })
            else if (store.hasSamples(key)) add(R.string.forget to { store.forgetSamples(key) })
        }
        AlertDialog.Builder(this).setTitle(store.label(key))
            .setItems(actions.map { getString(it.first) }.toTypedArray()) { _, i -> actions[i].second() }
            .show()
    }

    private fun chooseApp(key: String) =
        Apps.pick(this, store.label(key)) { store.assign(key, it.component); render() }

    private fun teach(key: String) =
        startActivityForResult(Intent(this, TeachActivity::class.java).putExtra(TeachActivity.KEY, key), 1)

    @Deprecated("Fine without androidx")
    override fun onActivityResult(request: Int, result: Int, data: Intent?) {
        val key = data?.getStringExtra(TeachActivity.KEY) ?: return
        if (result == RESULT_OK && store.appFor(key) == null) chooseApp(key)
    }

    private fun addGesture() {
        val name = EditText(this).apply { setHint(R.string.gesture_name); isSingleLine = true }
        val frame = LinearLayout(this).apply {
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(name, LinearLayout.LayoutParams(-1, -2))
        }
        AlertDialog.Builder(this).setTitle(R.string.add_gesture).setView(frame)
            .setPositiveButton(R.string.draw_it) { _, _ ->
                val key = Keys.custom(UUID.randomUUID().toString())
                store.rename(key, name.text.toString().trim().ifEmpty { getString(R.string.unnamed) })
                teach(key)
            }
            .setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun addWidget() {
        val manager = AppWidgetManager.getInstance(this)
        if (!manager.isRequestPinAppWidgetSupported ||
            !manager.requestPinAppWidget(PadWidget.component(this), null, null)
        ) Toast.makeText(this, R.string.add_by_hand, Toast.LENGTH_LONG).show()
    }

    private fun directOn() = getSystemService(AccessibilityManager::class.java)
        .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        .any { it.resolveInfo.serviceInfo.packageName == packageName }

    private fun explainDirect() {
        AlertDialog.Builder(this).setTitle(R.string.direct)
            .setMessage(getString(R.string.service_description) + "\n\n" + getString(R.string.direct_blocked))
            .setPositiveButton(R.string.open_settings) { _, _ ->
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            .setNegativeButton(android.R.string.cancel, null).show()
    }
}
