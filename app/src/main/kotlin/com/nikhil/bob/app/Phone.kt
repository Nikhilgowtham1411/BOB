package com.nikhil.bob.app

import android.Manifest
import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.nikhil.bob.core.ActionResult
import com.nikhil.bob.core.ActionStatus
import com.nikhil.bob.core.Contact

fun Context.granted(permission: String) = checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

/** Reads names and numbers when a command needs them. Returns null without permission. Nothing is stored. */
fun readContacts(context: Context): List<Contact>? {
    if (!context.granted(Manifest.permission.READ_CONTACTS)) return null
    val columns = arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER, Phone.TYPE, Phone.LABEL, Phone.IS_SUPER_PRIMARY)
    return runCatching {
        context.contentResolver.query(Phone.CONTENT_URI, columns, null, null, null)?.use { c ->
            buildList {
                while (c.moveToNext()) {
                    val name = c.getString(0) ?: continue
                    val number = c.getString(1) ?: continue
                    val type = Phone.getTypeLabel(context.resources, c.getInt(2), c.getString(3)).toString()
                    add(Contact(name, number, type, c.getInt(4) != 0))
                }
            }
        }
    }.getOrNull().orEmpty()
}

private var smsRequests = 0

/**
 * Sends through the phone's SMS service and reports what the radio answered. "Sent" means the
 * network accepted every part; it does not mean the other phone has received it.
 */
fun sendSms(context: Context, name: String, number: String, body: String, done: (ActionResult) -> Unit) {
    val app = context.applicationContext
    val main = Handler(Looper.getMainLooper())
    val action = "${app.packageName}.SMS_SENT.${++smsRequests}.${System.currentTimeMillis()}"
    var receiver: BroadcastReceiver? = null
    var timeout: Runnable? = null
    fun finish(result: ActionResult) {
        val active = receiver ?: return
        receiver = null
        timeout?.let(main::removeCallbacks)
        app.unregisterReceiver(active)
        done(result)
    }
    runCatching {
        val manager = if (Build.VERSION.SDK_INT >= 31) {
            app.getSystemService(SmsManager::class.java)
        } else {
            @Suppress("DEPRECATION")
            SmsManager.getDefault()
        }
        val parts = manager.divideMessage(body)
        var waiting = parts.size
        val listener = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                if (resultCode != Activity.RESULT_OK) {
                    finish(result(ActionStatus.FAILED, "$name ki SMS vellaledu (error $resultCode). Signal, balance, default SMS SIM check chey.", "SMS_$resultCode"))
                } else if (--waiting == 0) {
                    finish(result(ActionStatus.DONE, "Message sent to $name: \"$body\""))
                }
            }
        }
        receiver = listener
        ContextCompat.registerReceiver(app, listener, IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED)
        val sent = ArrayList(
            parts.indices.map { i ->
                PendingIntent.getBroadcast(app, i, Intent(action).setPackage(app.packageName), PendingIntent.FLAG_IMMUTABLE)
            },
        )
        timeout = Runnable {
            finish(result(ActionStatus.HANDED_OFF, "$name ki SMS phone ki ichanu, kani sent confirmation raaledu. Messages app lo check chey."))
        }.also { main.postDelayed(it, 30_000) }
        manager.sendMultipartTextMessage(number, null, parts, sent, null)
    }.onFailure {
        val failure = result(ActionStatus.FAILED, "$name ki SMS pampalekapoya (${it.javaClass.simpleName}).", it.javaClass.simpleName)
        if (receiver != null) finish(failure) else done(failure)
    }
}
