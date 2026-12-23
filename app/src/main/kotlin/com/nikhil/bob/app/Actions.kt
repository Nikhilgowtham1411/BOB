package com.nikhil.bob.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import com.nikhil.bob.core.Action
import com.nikhil.bob.core.ActionResult
import com.nikhil.bob.core.ActionStatus
import com.nikhil.bob.core.AppMatcher

fun result(status: ActionStatus, summary: String, code: String? = null) =
    ActionResult(status, summary, code, System.currentTimeMillis())

/** Runs a confirmed action and reports only what was actually observed. Calls [done] on the main thread. */
fun execute(context: Context, action: Action, done: (ActionResult) -> Unit) {
    val overlay = BobOverlayService.instance
    // Close the popup first so the target app is the active window.
    overlay?.closePanel()
    when (action) {
        is Action.Navigate, is Action.OpenChat, Action.Back, is Action.Scroll ->
            if (overlay == null) {
                done(result(ActionStatus.FAILED, "Vere app lopala pani cheyyadaniki Settings lo BOB bubble enable chey.", "NO_SERVICE"))
            } else {
                Navigator(overlay).run(action, done)
            }
        else -> done(launch(context, action))
    }
}

fun launchIntent(context: Context, name: String): Intent? {
    val pm = context.packageManager
    val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
    val index = AppMatcher.best(name, apps.map { it.loadLabel(pm).toString() }) ?: return null
    return pm.getLaunchIntentForPackage(apps[index].activityInfo.packageName)
}

private fun launch(context: Context, action: Action): ActionResult {
    val intent = when (action) {
        is Action.OpenApp -> launchIntent(context, action.name)
            ?: return result(ActionStatus.FAILED, "\"${action.name}\" app dorakaledu. Full peru cheppu.", "APP_NOT_FOUND")
        is Action.Dial -> Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", action.number, null))
        is Action.Sms -> Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", action.number, null))
            .putExtra("sms_body", action.body)
        is Action.Timer -> Intent(AlarmClock.ACTION_SET_TIMER)
            .putExtra(AlarmClock.EXTRA_LENGTH, action.seconds)
            .putExtra(AlarmClock.EXTRA_SKIP_UI, false)
        is Action.Alarm -> Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, action.hour)
            .putExtra(AlarmClock.EXTRA_MINUTES, action.minute)
            .putExtra(AlarmClock.EXTRA_SKIP_UI, false)
        is Action.Share -> Intent.createChooser(
            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, action.text), "Share",
        )
        else -> return result(ActionStatus.FAILED, "Adi cheyyalenu.", "UNSUPPORTED")
    }
    // Needed because the request can come from the service or the application context.
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching {
        context.startActivity(intent)
        result(ActionStatus.HANDED_OFF, "Open chesa.")
    }.getOrElse { result(ActionStatus.FAILED, "Ee phone lo adi open avvaledu.", it.javaClass.simpleName) }
}
