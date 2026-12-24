package com.nikhil.bob.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityNodeInfo
import com.nikhil.bob.core.Action
import com.nikhil.bob.core.ActionResult
import com.nikhil.bob.core.ActionStatus

private typealias Node = AccessibilityNodeInfo

/**
 * Moves around inside supported apps. It reads the screen only while running a command. The one
 * button with an outside effect it presses is WhatsApp's Send, only for [Action.Send]; never call, pay or delete. App updates can change ids, so every step can fail honestly.
 */
class Navigator(private val service: AccessibilityService) {
    private val main = Handler(Looper.getMainLooper())

    private class Tab(val labels: List<String>, val ids: List<String> = emptyList(), val atTop: Boolean = false)

    private val packages = mapOf(
        "instagram" to "com.instagram.android",
        "youtube" to "com.google.android.youtube",
        "whatsapp" to "com.whatsapp",
    )

    private val tabs = mapOf(
        "instagram" to mapOf(
            "home" to Tab(listOf("Home"), listOf("feed_tab")),
            "search" to Tab(listOf("Search and explore", "Search"), listOf("search_tab")),
            "reels" to Tab(listOf("Reels"), listOf("clips_tab")),
            "profile" to Tab(listOf("Profile"), listOf("profile_tab")),
            // Depending on the version this is a bottom tab or the icon at the top right of Home.
            "messages" to Tab(
                listOf("Message", "Messages", "Direct", "Direct messages", "Messenger"),
                listOf("direct_tab", "action_bar_inbox_button"),
                atTop = true,
            ),
        ),
        "youtube" to mapOf(
            "home" to Tab(listOf("Home")),
            "shorts" to Tab(listOf("Shorts")),
            "subscriptions" to Tab(listOf("Subscriptions")),
        ),
        "whatsapp" to mapOf(
            "chats" to Tab(listOf("Chats")),
            "updates" to Tab(listOf("Updates")),
            "calls" to Tab(listOf("Calls")),
        ),
    )

    fun run(action: Action, done: (ActionResult) -> Unit) {
        when (action) {
            // The popup needs a moment to disappear before global actions reach the app underneath.
            Action.Back -> later(400) { done(back()) }
            is Action.Scroll -> later(400) { scroll(action.forward, done) }
            is Action.Navigate -> navigate(action, done)
            is Action.OpenChat -> openChat(action, done)
            is Action.Send -> openChat(Action.OpenChat(action.name, action.body)) { typed ->
                // Only a draft this run typed into the verified chat may be sent.
                if (typed.status == ActionStatus.DONE) pressSend(action, done) else done(typed)
            }
            else -> done(fail("Adi cheyyalenu."))
        }
    }

    private fun fail(why: String) = result(ActionStatus.FAILED, why, "NAVIGATION")
    private fun later(ms: Long, block: () -> Unit) = main.postDelayed(block, ms)
    private fun root(pkg: String): Node? = service.rootInActiveWindow?.takeIf { it.packageName == pkg }

    private fun foreignApp(): Boolean = service.rootInActiveWindow?.packageName.let { it != null && it != service.packageName }

    private fun back(): ActionResult {
        if (!foreignApp()) return fail("Vere app lo unnappudu bubble nunchi \"back po\" cheppu.")
        return if (service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)) {
            result(ActionStatus.HANDED_OFF, "Back vellanu.")
        } else {
            fail("Back avvaledu.")
        }
    }

    private fun scroll(forward: Boolean, done: (ActionResult) -> Unit) {
        if (Build.VERSION.SDK_INT < 24) return done(fail("Scroll ki Android 7 leda kotthadi kavali."))
        if (!foreignApp()) return done(fail("Vere app lo unnappudu bubble nunchi cheppu."))
        val screen = service.resources.displayMetrics
        val x = screen.widthPixels / 2f
        val low = screen.heightPixels * 0.72f
        val high = screen.heightPixels * 0.28f
        val path = Path().apply {
            moveTo(x, if (forward) low else high)
            lineTo(x, if (forward) high else low)
        }
        val gesture = GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, 250)).build()
        val started = service.dispatchGesture(
            gesture,
            object : AccessibilityService.GestureResultCallback() {
                override fun onCompleted(description: GestureDescription?) = done(result(ActionStatus.HANDED_OFF, "Swipe chesa."))
                override fun onCancelled(description: GestureDescription?) = done(fail("Swipe aagipoyindi."))
            },
            null,
        )
        if (!started) done(fail("Swipe avvaledu."))
    }

    /** Brings [app] to the front if needed, then retries [find] for a few seconds. */
    private fun <T> inside(app: String, find: (Node) -> T?, missing: () -> Unit, found: (T) -> Unit) {
        val pkg = packages.getValue(app)
        if (root(pkg) == null) {
            val intent = service.packageManager.getLaunchIntentForPackage(pkg)
            if (intent == null) return missing()
            service.startActivity(intent)
        }
        poll(16, { root(pkg)?.let(find) }, missing, found)
    }

    private fun <T> poll(tries: Int, find: () -> T?, missing: () -> Unit, found: (T) -> Unit) {
        later(400) {
            val value = find()
            when {
                value != null -> found(value)
                tries > 1 -> poll(tries - 1, find, missing, found)
                else -> missing()
            }
        }
    }

    private fun navigate(action: Action.Navigate, done: (ActionResult) -> Unit) {
        val pkg = packages[action.app] ?: return done(fail("${action.app} lopala inka support ledu."))
        val tab = tabs[action.app]?.get(action.destination) ?: return done(fail("${action.destination} inka support ledu."))
        val name = "${action.app} ${action.destination}"
        val missing = { done(fail("$name button kanapadaledu. App install/update check chey.")) }
        val press = press@{ node: Node ->
            if (!click(node)) return@press done(fail("$name nokkalekapoya."))
            later(900) {
                val selected = root(pkg)?.let { findTab(it, pkg, tab) }?.let(::isSelected) == true
                done(
                    if (selected) {
                        result(ActionStatus.DONE, "$name open ayyindi.")
                    } else {
                        result(ActionStatus.HANDED_OFF, "$name nokkanu, kani open ayyindo verify cheyyalekapoya.")
                    },
                )
            }
            Unit
        }
        inside(action.app, { findTab(it, pkg, tab) }, {
            // The Instagram inbox icon may exist only on Home, so go there once and look again.
            val home = if (action.app == "instagram" && action.destination == "messages") tabs[action.app]?.get("home") else null
            val homeButton = home?.let { h -> root(pkg)?.let { findTab(it, pkg, h) } }
            if (homeButton != null && click(homeButton)) {
                poll(8, { root(pkg)?.let { findTab(it, pkg, tab) } }, missing, press)
            } else {
                missing()
            }
        }, press)
    }

    /** Navigation bars sit at the edges; limiting to them avoids matching ordinary content. */
    private fun findTab(root: Node, pkg: String, tab: Tab): Node? {
        for (id in tab.ids) root.findAccessibilityNodeInfosByViewId("$pkg:id/$id").firstOrNull { it.isVisibleToUser }?.let { return it }
        val limit = service.resources.displayMetrics.heightPixels * 0.8f
        val top = service.resources.displayMetrics.heightPixels * 0.2f
        return all(root).firstOrNull { node ->
            val bounds = Rect().also(node::getBoundsInScreen)
            node.isVisibleToUser && (bounds.top > limit || ((tab.atTop || pkg == "com.whatsapp") && bounds.bottom < top)) &&
                tab.labels.any { label -> says(node, label) }
        }
    }

    private fun says(node: Node, label: String): Boolean {
        val description = node.contentDescription?.toString()?.substringBefore(',')?.trim()
        return description.equals(label, true) || node.text?.toString()?.trim().equals(label, true)
    }

    private fun all(root: Node): Sequence<Node> = sequence {
        val queue = ArrayDeque(listOf(root))
        var seen = 0
        while (queue.isNotEmpty() && seen++ < 1500) {
            val node = queue.removeFirst()
            yield(node)
            for (i in 0 until node.childCount) node.getChild(i)?.let(queue::add)
        }
    }

    private fun click(node: Node): Boolean {
        var current: Node? = node
        repeat(6) {
            val n = current ?: return false
            if (n.isClickable) return n.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            current = n.parent
        }
        return false
    }

    private fun isSelected(node: Node) =
        node.isSelected || node.parent?.isSelected == true || all(node).any { it.isSelected }

    private fun clean(text: CharSequence?) = text?.toString()?.lowercase()?.removeSuffix("(you)")?.trim().orEmpty()

    /** Exact-name matches in a list, ignoring anything typed into a box. */
    private fun rows(root: Node, chat: String): List<Node> =
        all(root).filter { it.isVisibleToUser && !it.isEditable && clean(it.text) == clean(chat) }.toList()

    private fun openChat(action: Action.OpenChat, done: (ActionResult) -> Unit) {
        val pkg = packages.getValue("whatsapp")
        val missing = { done(fail("\"${action.chat}\" chat dorakaledu. WhatsApp lo unna peru exact ga cheppu.")) }
        inside("whatsapp", { it }, { done(fail("WhatsApp open avvaledu.")) }) { start ->
            if (header(start, action.chat)) return@inside typeDraft(action, done)
            // Already inside some other chat: go back to the list first.
            if (entry(start) != null) service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            later(700) {
                val visible = root(pkg)?.let { rows(it, action.chat) }.orEmpty()
                if (visible.isNotEmpty()) {
                    choose(visible, action, done)
                } else {
                    search(action.chat)
                    poll(8, { root(pkg)?.let { rows(it, action.chat) }?.takeIf { it.isNotEmpty() } }, missing) {
                        choose(it, action, done)
                    }
                }
            }
        }
    }

    private fun search(chat: String) {
        val pkg = packages.getValue("whatsapp")
        val root = root(pkg) ?: return
        val box = listOf("my_search_bar", "menuitem_search")
            .flatMap { root.findAccessibilityNodeInfosByViewId("$pkg:id/$it") }.firstOrNull()
            ?: all(root).firstOrNull { it.isVisibleToUser && it.contentDescription?.toString()?.startsWith("Search", true) == true }
            ?: return
        click(box)
        later(700) {
            root(pkg)?.let { r -> all(r).firstOrNull { it.isEditable } }?.let { setText(it, chat) }
        }
    }

    private fun choose(matches: List<Node>, action: Action.OpenChat, done: (ActionResult) -> Unit) {
        val pkg = packages.getValue("whatsapp")
        // Two chats with one name means guessing, so stop.
        if (matches.size > 1) return done(fail("\"${action.chat}\" peru tho okati kante ekkuva unnayi. Nuvve select chey."))
        if (!click(matches.first())) return done(fail("Chat open avvaledu."))
        poll(8, { root(pkg)?.takeIf { header(it, action.chat) } }, { done(fail("Correct chat open ayyindo verify cheyyalekapoya. Emi type cheyyaledu.")) }) {
            typeDraft(action, done)
        }
    }

    private fun entry(root: Node) = root.findAccessibilityNodeInfosByViewId("com.whatsapp:id/entry").firstOrNull()

    /** True only when an open conversation is titled [chat]. */
    private fun header(root: Node, chat: String): Boolean =
        entry(root) != null && root.findAccessibilityNodeInfosByViewId("com.whatsapp:id/conversation_contact_name")
            .any { clean(it.text) == clean(chat) }

    private fun typeDraft(action: Action.OpenChat, done: (ActionResult) -> Unit) {
        val message = action.message ?: return done(result(ActionStatus.DONE, "${action.chat} chat open chesa."))
        val box = root("com.whatsapp")?.let(::entry) ?: return done(fail("Chat open chesa, kani type box kanapadaledu."))
        val showsHint = Build.VERSION.SDK_INT >= 26 && box.isShowingHintText
        val existing = box.text?.toString().orEmpty()
        if (!showsHint && existing.isNotBlank() && !existing.equals("Message", true)) {
            return done(fail("Chat lo already draft undi, daanni marchaledu."))
        }
        done(
            if (setText(box, message)) {
                result(ActionStatus.DONE, "${action.chat} chat lo \"$message\" type chesa. Send nuvve nokku.")
            } else {
                fail("Chat open chesa, kani type cheyyalekapoya.")
            },
        )
    }

    private fun pressSend(action: Action.Send, done: (ActionResult) -> Unit) {
        val pkg = packages.getValue("whatsapp")
        val unsent = "${action.name} chat lo message type chesa, kani Send nokkalekapoya. Adi inka vellaledu."
        fun button(root: Node) = root.findAccessibilityNodeInfosByViewId("$pkg:id/send").firstOrNull { it.isVisibleToUser }
        // The button replaces the microphone a moment after the text appears.
        poll(6, { root(pkg)?.takeIf { header(it, action.name) && entry(it)?.text?.toString() == action.body }?.let(::button) }, { done(fail(unsent)) }) { send ->
            if (!click(send)) return@poll done(fail(unsent))
            poll(8, {
                root(pkg)?.takeIf { r ->
                    header(r, action.name) && entry(r)?.text?.toString() != action.body &&
                        all(r).any { !it.isEditable && it.text?.toString() == action.body }
                }
            }, {
                done(result(ActionStatus.HANDED_OFF, "Send nokkanu, kani message chat lo verify cheyyalekapoya. WhatsApp check chey."))
            }) {
                done(result(ActionStatus.DONE, "${action.name} ki WhatsApp message pampa: \"${action.body}\". Net lekapothe pending lo untundi; tick check chey."))
            }
        }
    }

    private fun setText(node: Node, text: String) = node.performAction(
        AccessibilityNodeInfo.ACTION_SET_TEXT,
        Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text) },
    )
}
