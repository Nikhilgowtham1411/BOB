package com.nikhil.bob.app

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.nikhil.bob.BuildConfig
import com.nikhil.bob.core.SessionState
import kotlin.math.abs

/**
 * The floating bubble and its popup. As an accessibility service it can also move around inside
 * other apps, but only when a command asks for it (see [Navigator]).
 */
class BobOverlayService : AccessibilityService() {
    private val screen by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }
    private val brain by lazy { Brain.get(this) }
    private var bubble: View? = null
    private var panel: View? = null
    private var render: (() -> Unit)? = null

    val panelOpen get() = panel != null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        showBubble()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun showBubble() {
        if (bubble != null) return
        val view = TextView(this).apply {
            text = "BOB"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(-1)
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFFD18BFF.toInt(), 0xFF55E7FF.toInt())).apply { shape = GradientDrawable.OVAL; setStroke(dp(2), 0xFFB8F5FF.toInt()) }
            contentDescription = "Open BOB assistant"
            isClickable = true
        }
        val lp = WindowManager.LayoutParams(
            dp(56), dp(56),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = dp(8)
            y = dp(180)
        }
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var dragged = false
        view.setOnClickListener { openPanel() }
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startX = lp.x
                    startY = lp.y
                    dragged = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downX).toInt()
                    val dy = (event.rawY - downY).toInt()
                    if (abs(dx) > dp(8) || abs(dy) > dp(8)) dragged = true
                    if (dragged) {
                        lp.x = (startX - dx).coerceAtLeast(0)
                        lp.y = (startY + dy).coerceAtLeast(0)
                        screen.updateViewLayout(v, lp)
                    }
                }
                MotionEvent.ACTION_UP -> if (!dragged) v.performClick()
            }
            true
        }
        screen.addView(view, lp)
        bubble = view
    }

    private fun button(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        setOnClickListener { onClick() }
    }

    private fun label(size: Float, color: Int) = TextView(this).apply {
        textSize = size
        setTextColor(color)
    }

    private fun row(vararg views: View) = LinearLayout(this).apply { views.forEach { addView(it) } }

    private fun weighted(view: View) = view.apply { layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f) }

    private fun openPanel() {
        if (panel != null) return
        val state = label(16f, -1)
        val chat = label(15f, -1)
        val notice = label(13f, 0xFFFFB4AB.toInt())
        val summary = label(14f, 0xFFD7B8FF.toInt())
        val confirm = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(summary)
            addView(row(button("Confirm") { brain.confirm() }, button("Cancel") { brain.cancel() }))
        }
        val input = EditText(this).apply {
            hint = "Type chey..."
            setTextColor(-1)
            setHintTextColor(0xFFAAAAAA.toInt())
            contentDescription = "Message to BOB"
            maxLines = 3
        }
        val scroll = ScrollView(this).apply { addView(chat) }
        val choices = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val content = object : LinearLayout(this) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode != KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(event)
                if (event.action == KeyEvent.ACTION_UP) closePanel()
                return true
            }
        }.apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(8), dp(14), dp(10))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xF2182540.toInt(), 0xF20A1020.toInt())).apply { cornerRadius = dp(24).toFloat(); setStroke(dp(1), 0xFF55E7FF.toInt()) }
            addView(row(weighted(state), button("App") { openApp(false) }, button("✕") { closePanel() }))
            addView(scroll, LinearLayout.LayoutParams(MATCH_PARENT, dp(170)))
            addView(notice)
            addView(choices)
            addView(confirm)
            addView(
                row(
                    weighted(input),
                    button("Send") {
                        val text = input.text.toString()
                        input.setText("")
                        brain.send(text)
                    },
                ),
            )
            addView(row(weighted(button("Mic") { mic() }), weighted(button("Stop") { brain.stop() })))
        }
        val lp = WindowManager.LayoutParams(
            MATCH_PARENT, WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }
        render = {
            state.text = when {
                brain.thinking -> "BOB · AI alochisthundi..."
                brain.state == SessionState.LISTENING -> "BOB · vintunna..."
                brain.state == SessionState.SPEAKING -> "BOB · matladuthunna..."
                brain.state == SessionState.EXECUTING -> "BOB · chesthunna..."
                else -> "BOB ${BuildConfig.VERSION_NAME}"
            }
            val text = brain.data.messages.takeLast(6).joinToString("\n\n") { (if (it.fromUser) "Nuvvu: " else "BOB: ") + it.text }
            if (chat.text.toString() != text) {
                chat.text = text.ifEmpty { "Cheppu, em cheyali?" }
                scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
            }
            notice.text = brain.notice.orEmpty()
            notice.visibility = if (brain.notice == null) View.GONE else View.VISIBLE
            choices.removeAllViews()
            brain.choices.forEach { name -> choices.addView(button(name) { brain.send(name) }) }
            summary.text = brain.pending?.summary.orEmpty()
            confirm.visibility = if (brain.pending == null) View.GONE else View.VISIBLE
        }
        screen.addView(content, lp)
        panel = content
        bubble?.visibility = View.GONE
        brain.onChange = render
        render?.invoke()
    }

    private fun mic() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            brain.listen()
        } else {
            openApp(true)
        }
    }

    private fun openApp(askMic: Boolean) {
        closePanel()
        startActivity(
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(MainActivity.ASK_MIC, askMic),
        )
    }

    fun closePanel() {
        val view = panel ?: return
        brain.stopListening()
        brain.onChange = null
        render = null
        panel = null
        runCatching { screen.removeView(view) }
        bubble?.visibility = View.VISIBLE
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onDestroy() {
        closePanel()
        bubble?.let { runCatching { screen.removeView(it) } }
        bubble = null
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        var instance: BobOverlayService? = null
            private set
    }
}
