package com.nikhil.bob.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import com.nikhil.bob.core.Action
import com.nikhil.bob.core.ActionResult
import com.nikhil.bob.core.ActionStatus
import com.nikhil.bob.core.AppMatcher

/** Hands a confirmed action to Android and reports only what Android told us. */
fun execute(context: Context, action: Action): ActionResult {
    fun failed(why: String, code: String) = ActionResult(ActionStatus.FAILED, why, code, System.currentTimeMillis())
    val intent = when (action) {
        is Action.OpenApp -> {
            val pm = context.packageManager
            val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            val i = AppMatcher.best(action.name, apps.map { it.loadLabel(pm).toString() })
                ?: return failed("\"${action.name}\" app dorakaledu. Full peru cheppu.", "APP_NOT_FOUND")
            pm.getLaunchIntentForPackage(apps[i].activityInfo.packageName) ?: return failed("Aa app open avvadu.", "NOT_LAUNCHABLE")
        }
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
    }
    return runCatching {
        context.startActivity(intent)
        ActionResult(ActionStatus.HANDED_OFF, "Open chesa. Migilindi akkada chudu.", timestamp = System.currentTimeMillis())
    }.getOrElse { failed("Ee phone lo adi open avvaledu.", it.javaClass.simpleName) }
}
