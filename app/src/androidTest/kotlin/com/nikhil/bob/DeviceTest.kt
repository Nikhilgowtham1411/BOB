package com.nikhil.bob

import android.app.UiAutomation
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Configurator
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern

/** Drives the real bubble and popup on a device. Instagram and WhatsApp are not available here. */
@RunWith(AndroidJUnit4::class)
class DeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = "com.nikhil.bob"

    private fun shell(command: String) {
        instrumentation.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
            .executeShellCommand(command).use { fd -> java.io.FileInputStream(fd.fileDescriptor).readBytes() }
    }

    private fun UiDevice.need(selector: androidx.test.uiautomator.BySelector, what: String): UiObject2 {
        val found = wait(Until.findObject(selector), 20_000)
        if (found == null) shot("missing")
        assertNotNull("not found: $what", found)
        return found
    }

    private fun shot(name: String) = shell("screencap -p /data/local/tmp/bob-screens/$name.png")

    @Test fun bubbleOpensPopupAndRunsCommands() {
        // Without this UiAutomator switches off the accessibility service under test.
        Configurator.getInstance().uiAutomationFlags = UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES
        val device = UiDevice.getInstance(instrumentation)
        shell("mkdir -p /data/local/tmp/bob-screens")
        shell("settings put secure enabled_accessibility_services $app/com.nikhil.bob.app.BobOverlayService")
        shell("settings put secure accessibility_enabled 1")

        val launch = instrumentation.targetContext.packageManager.getLaunchIntentForPackage(app)!!
        instrumentation.targetContext.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        device.need(By.text("Settings"), "app screen")
        shot("1-app")
        device.pressHome()

        // Popup answers without opening the app.
        fun say(text: String) {
            device.need(By.desc("Open BOB assistant"), "bubble").click()
            device.need(By.desc("Message to BOB"), "popup input").text = text
            device.need(By.text("Send"), "send").click()
        }
        say("unava")
        device.need(By.textContains("Nenu bagunna"), "reply to unava")
        shot("2-popup")
        device.need(By.text("✕"), "close").click()

        // A low-risk command runs from the popup and really leaves the current screen.
        say("5 minutes timer")
        assertTrue("clock app did not open", device.wait(Until.hasObject(By.pkg(Pattern.compile(".*(clock|alarm).*"))), 20_000))
        shot("3-timer")

        device.pressHome()
        say("open settings")
        assertTrue("settings did not open", device.wait(Until.hasObject(By.pkg("com.android.settings")), 20_000))
        // "back po" acts on the app underneath the popup.
        say("back po")
        assertTrue("back did not leave settings", device.wait(Until.gone(By.pkg("com.android.settings")), 20_000))
        shot("4-back")
    }
}
