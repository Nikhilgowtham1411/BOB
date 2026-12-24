package com.nikhil.bob.app

import android.Manifest
import android.app.DownloadManager
import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import com.nikhil.bob.core.Action
import com.nikhil.bob.core.ActionResult
import com.nikhil.bob.core.ActionStatus
import com.nikhil.bob.core.AppMatcher
import com.nikhil.bob.core.Channel

fun result(status: ActionStatus, summary: String, code: String? = null) =
    ActionResult(status, summary, code, System.currentTimeMillis())

/** Runs a confirmed action and reports only what was actually observed. Calls [done] on the main thread. */
fun execute(context: Context, action: Action, done: (ActionResult) -> Unit) {
    val overlay = BobOverlayService.instance
    // Close the popup first so the target app is the active window.
    overlay?.closePanel()
    val permission = permissionFor(action)
    if (permission != null && !context.granted(permission)) {
        return done(result(ActionStatus.DENIED, "Permission ivvaledu, anduke cheyyaledu.", NEEDS + permission))
    }
    val send = action as? Action.Send
    when {
        send?.channel == Channel.SMS ->
            if (send.number.isEmpty()) {
                done(result(ActionStatus.FAILED, "SMS ki contact peru leda number kavali.", "NO_NUMBER"))
            } else {
                sendSms(context, send.name, send.number, send.body, done)
            }
        send != null || action is Action.Navigate || action is Action.OpenChat || action == Action.Back || action is Action.Scroll ->
            if (overlay == null) {
                done(result(ActionStatus.FAILED, "Vere app lopala pani cheyyadaniki Settings lo BOB bubble enable chey.", "NO_SERVICE"))
            } else {
                Navigator(overlay).run(action, done)
            }
        action is Action.Torch -> done(torch(context, action.on))
        else -> done(launch(context, action))
    }
}

const val NEEDS = "PERMISSION:"

private fun permissionFor(action: Action) = when {
    action is Action.Send && action.channel == Channel.SMS -> Manifest.permission.SEND_SMS
    action is Action.Call -> Manifest.permission.CALL_PHONE
    else -> null
}

private fun torch(context: Context, on: Boolean): ActionResult = runCatching {
    val cameras = context.getSystemService(CameraManager::class.java)
    val id = cameras.cameraIdList.first {
        cameras.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
    }
    cameras.setTorchMode(id, on)
    result(ActionStatus.DONE, "Torch ${if (on) "on" else "off"} chesa.")
}.getOrElse { result(ActionStatus.FAILED, "Torch marchalekapoya. Camera vere app vaaduthundemo chudu.", it.javaClass.simpleName) }

/** Asks a player to play; if none accepts that, shows search results and says so. */
private fun play(context: Context, action: Action.Play): ActionResult {
    val pkg = if (action.app == "youtube") "com.google.android.youtube" else null
    fun start(intent: Intent) = runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    val playing = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
        .putExtra(SearchManager.QUERY, action.query).setPackage(pkg)
    if (start(playing)) return result(ActionStatus.HANDED_OFF, "\"${action.query}\" play cheyyamani app ki cheppa.")
    val search = Intent(Intent.ACTION_SEARCH).putExtra(SearchManager.QUERY, action.query).setPackage(pkg)
    if (pkg != null && start(search)) {
        return result(ActionStatus.HANDED_OFF, "YouTube lo \"${action.query}\" results chupistunna. Video nuvve select chey.")
    }
    return result(ActionStatus.FAILED, "Play cheyyagalige app dorakaledu.", "NO_PLAYER")
}

fun launchIntent(context: Context, name: String): Intent? {
    val pm = context.packageManager
    val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
    val index = AppMatcher.best(name, apps.map { it.loadLabel(pm).toString() }) ?: return null
    return pm.getLaunchIntentForPackage(apps[index].activityInfo.packageName)
}

private fun launch(context: Context, action: Action): ActionResult {
    if (action is Action.Play) return play(context, action)
    val intent = when (action) {
        is Action.OpenApp -> launchIntent(context, action.name)
            ?: return result(ActionStatus.FAILED, "\"${action.name}\" app dorakaledu. Full peru cheppu.", "APP_NOT_FOUND")
        is Action.Call -> Intent(Intent.ACTION_CALL, Uri.fromParts("tel", action.number, null))
        is Action.SystemPanel -> Intent(if (action.bluetooth) Settings.ACTION_BLUETOOTH_SETTINGS else Settings.ACTION_WIFI_SETTINGS)
        Action.Downloads -> Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)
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
        val said = when (action) {
            is Action.Call -> "${action.name} ki call chesthunna."
            is Action.SystemPanel -> "Android apps ki direct on/off cheyyanivvadu. Settings open chesa, akkada toggle nokku."
            else -> "Open chesa."
        }
        result(ActionStatus.HANDED_OFF, said)
    }.getOrElse { result(ActionStatus.FAILED, "Ee phone lo adi open avvaledu.", it.javaClass.simpleName) }
}
