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
import com.nikhil.bob.core.SessionState
import kotlin.math.abs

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

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }

    private fun showBubble() {
        if (bubble != null) return
        val view = TextView(this).apply {
            text = "BOB"; textSize = 14f; typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER; setTextColor(-1); background = rounded(0xFF6842A6.toInt(), 28)
            contentDescription = "Open BOB assistant"; isClickable = true
        }
        val lp = WindowManager.LayoutParams(dp(56), dp(56), WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.END; x = dp(8); y = dp(180)
        }
        var downX=0f; var downY=0f; var startX=0; var startY=0; var dragged=false
        view.setOnClickListener { openPanel() }
        view.setOnTouchListener { v,e ->
            when(e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX=e.rawX; downY=e.rawY; startX=lp.x; startY=lp.y; dragged=false }
                MotionEvent.ACTION_MOVE -> {
                    val dx=(e.rawX-downX).toInt(); val dy=(e.rawY-downY).toInt()
                    if(abs(dx)>dp(8)||abs(dy)>dp(8)) dragged=true
                    if(dragged){ lp.x=(startX-dx).coerceAtLeast(0); lp.y=(startY+dy).coerceAtLeast(0); screen.updateViewLayout(v,lp) }
                }
                MotionEvent.ACTION_UP -> if(!dragged) v.performClick()
            }
            true
        }
        screen.addView(view,lp); bubble=view
    }

    private fun button(label:String, action:()->Unit)=Button(this).apply { text=label; isAllCaps=false; setOnClickListener{action()} }
    private fun label(size:Float,color:Int)=TextView(this).apply { textSize=size; setTextColor(color) }
    private fun row(vararg v:View)=LinearLayout(this).apply { v.forEach(::addView) }
    private fun weighted(v:View)=v.apply{ layoutParams=LinearLayout.LayoutParams(0,WRAP_CONTENT,1f) }

    private fun openPanel() {
        if(panel!=null) return
        val state=label(16f,-1); val chat=label(15f,-1); val notice=label(13f,0xFFFFB4AB.toInt()); val summary=label(14f,0xFFD7B8FF.toInt())
        val inbox=label(13f,0xFFFFFFFF.toInt())
        val inboxBox=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; addView(inbox) }
        val confirmation=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL; addView(summary)
            addView(row(button("Confirm"){brain.confirm()},button("Cancel"){brain.cancel()}))
        }
        val input=EditText(this).apply { hint="Type chey..."; setTextColor(-1); setHintTextColor(0xFFAAAAAA.toInt()); contentDescription="Message to BOB"; maxLines=3 }
        val scroll=ScrollView(this).apply { addView(chat) }
        val content=object:LinearLayout(this){
            override fun dispatchKeyEvent(event:KeyEvent):Boolean {
                if(event.keyCode!=KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(event)
                if(event.action==KeyEvent.ACTION_UP) closePanel()
                return true
            }
        }.apply {
            orientation=LinearLayout.VERTICAL; setPadding(dp(14),dp(8),dp(14),dp(10)); background=rounded(0xF21C1826.toInt(),20)
            addView(row(weighted(state),button("App"){openApp(false)},button("✕"){closePanel()}))
            addView(scroll,LinearLayout.LayoutParams(MATCH_PARENT,dp(150)))
            addView(notice)
            addView(row(button("Notifications"){openNotificationsSettings()},button("Refresh"){refreshNotifications()}))
            addView(inboxBox,LinearLayout.LayoutParams(MATCH_PARENT,dp(105)))
            addView(confirmation)
            addView(row(weighted(input),button("Send"){val t=input.text.toString();input.setText("");brain.send(t)}))
            addView(row(weighted(button("Mic"){mic()}),weighted(button("Stop"){brain.stop()})))
        }
        val lp=WindowManager.LayoutParams(MATCH_PARENT,WRAP_CONTENT,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT).apply { gravity=Gravity.BOTTOM; softInputMode=WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE }
        render = {
            state.text=when{
                brain.thinking->"BOB · alochisthunna..."
                brain.state==SessionState.LISTENING->"BOB · vintunna..."
                brain.state==SessionState.SPEAKING->"BOB · matladuthunna..."
                brain.state==SessionState.EXECUTING->"BOB · chesthunna..."
                else->"BOB"
            }
            val transcript=brain.data.messages.takeLast(5).joinToString("\n\n"){(if(it.fromUser)"Nuvvu: " else "BOB: ")+it.text}
            if(chat.text.toString()!=transcript){chat.text=transcript.ifEmpty{"Cheppu, em cheyali?"};scroll.post{scroll.fullScroll(View.FOCUS_DOWN)}}
            notice.text=brain.notice.orEmpty(); notice.visibility=if(brain.notice==null)View.GONE else View.VISIBLE
            summary.text=brain.pending?.summary.orEmpty(); confirmation.visibility=if(brain.pending==null)View.GONE else View.VISIBLE
            val items=NotificationInboxRepository.get(this).all().take(4)
            inbox.text=if(items.isEmpty()) "Recent notifications: none" else items.joinToString("\n") { "• ${it.appLabel}: ${it.title} — ${it.text}".take(220) }
        }
        screen.addView(content,lp); panel=content; bubble?.visibility=View.GONE; brain.onChange=render; render?.invoke()
    }

    private fun mic() {
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED) brain.listen()
        else openApp(true)
    }
    private fun openApp(askMic:Boolean) {
        closePanel()
        startActivity(Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(MainActivity.ASK_MIC,askMic))
    }
    private fun openNotificationsSettings() {
        startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun replyToNotification(key: String, message: String) {
        val item = NotificationInboxRepository.get(this).find(key) ?: return
        val capability = item.actions.firstOrNull { it.freeForm && it.remoteInputKeys.isNotEmpty() }
        if (capability == null) {
            brain.notice = "Ee notification ki quick-reply action ledu. WhatsApp open chesi manual ga reply chey."
            render?.invoke()
            return
        }
        val proposal = brain.prepareNotificationReply(key, capability.label, message)
        if (proposal == null) {
            brain.notice = "Reply draft create cheyyalekapoya."
            render?.invoke()
            return
        }
        render?.invoke()
    }

    private fun confirmNotificationReply(key: String) {
        val item = NotificationInboxRepository.get(this).find(key) ?: return
        val capability = item.actions.firstOrNull { it.freeForm && it.remoteInputKeys.isNotEmpty() } ?: return
        val draft = brain.pendingNotificationReply ?: return
        runCatching {
            val remoteInputs = item.actions.first { it === capability }
            val remote = android.app.RemoteInput.Builder(capability.remoteInputKeys.first())
                .setLabel("Reply")
                .build()
            val fillIn = Intent()
            android.app.RemoteInput.addResultsToIntent(arrayOf(remote), fillIn, android.os.Bundle().apply {
                putCharSequence(capability.remoteInputKeys.first(), draft.message)
            })
            capability.pendingIntent.send(this, 0, fillIn)
            brain.clearPendingNotificationReply()
            brain.notice = "Reply action ki draft handoff chesa. App result verify cheyyaledu."
        }.onFailure {
            brain.notice = "Quick reply fail ayyindi. Message send avvaledu ani verify chey."
        }
        render?.invoke()
    }

    fun refreshNotifications(){ render?.invoke() }
    fun closePanel(){
        val view=panel?:return
        brain.stopListening(); brain.onChange=null; render=null; panel=null
        runCatching{screen.removeView(view)}; bubble?.visibility=View.VISIBLE
    }
    override fun onAccessibilityEvent(event:AccessibilityEvent?)=Unit
    override fun onInterrupt()=Unit
    override fun onDestroy(){
        closePanel(); bubble?.let{runCatching{screen.removeView(it)}}; bubble=null
        if(instance===this) instance=null
        super.onDestroy()
    }
    companion object { var instance:BobOverlayService?=null; private set }
}
