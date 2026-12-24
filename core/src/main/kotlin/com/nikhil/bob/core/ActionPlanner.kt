package com.nikhil.bob.core

/** Turns a complete intent into a typed proposal. Calls no Android API. */
class ActionPlanner {
    private var nextId = 0L

    fun plan(intent: IntentResult, status: Status, channel: Channel = Channel.SMS): ActionProposal? {
        if (intent.requiresClarification) return null
        val s = intent.slots
        val action = when (intent.intent) {
            IntentType.OPEN_APP -> Action.OpenApp(s.getValue("app"))
            IntentType.CALL -> Action.Call(s["name"] ?: s.getValue("number"), s.getValue("number"))
            IntentType.MESSAGE -> Action.Send(
                s["name"] ?: s.getValue("number"), s.getValue("number"), s.getValue("body"),
                s["channel"]?.let(Channel::valueOf) ?: channel,
            )
            IntentType.DEVICE -> when (s.getValue("what")) {
                "torch" -> Action.Torch(s.getValue("on").toBoolean())
                "bluetooth" -> Action.SystemPanel(bluetooth = true)
                "wifi" -> Action.SystemPanel(bluetooth = false)
                "downloads" -> Action.Downloads
                else -> Action.Play(s.getValue("query"), s["app"])
            }
            IntentType.TIMER -> Action.Timer(s.getValue("seconds").toInt())
            IntentType.ALARM -> s.getValue("time").split(":").let { Action.Alarm(it[0].toInt(), it[1].toInt()) }
            IntentType.DRAFT_REPLY -> {
                val used = s["status"]?.let(Status::valueOf) ?: status
                if (used == Status.FREE) return null else Action.Share(used.template)
            }
            IntentType.NAVIGATE -> {
                val app = s.getValue("app")
                val destination = s.getValue("destination")
                if (Destinations.byApp[app]?.contains(destination) != true) return null
                Action.Navigate(app, destination)
            }
            IntentType.CHAT -> {
                val text = s["message"]
                if (s["send"] == "true" && text != null) {
                    Action.Send(s.getValue("chat"), "", text, Channel.WHATSAPP)
                } else {
                    Action.OpenChat(s.getValue("chat"), text)
                }
            }
            IntentType.BACK -> Action.Back
            IntentType.SCROLL -> Action.Scroll(s["direction"] != "up")
            else -> return null
        }
        return propose(action)
    }

    /** A direct command runs at once. [confirm] forces a tap, used for anything a model suggested. */
    fun propose(action: Action, confirm: Boolean = false): ActionProposal {
        val (summary, risk) = when (action) {
            is Action.OpenApp -> "Open app: ${action.name}" to RiskLevel.LOW
            is Action.Timer -> "Timer: ${action.seconds / 60}m ${action.seconds % 60}s" to RiskLevel.REVERSIBLE
            is Action.Alarm -> "Alarm: %d:%02d".format(action.hour, action.minute) to RiskLevel.REVERSIBLE
            is Action.Call -> "Call ${action.name}" to RiskLevel.EXTERNAL
            is Action.Send -> "${action.channel.label} to ${action.name}: ${action.body}" to RiskLevel.EXTERNAL
            is Action.Torch -> "Torch ${if (action.on) "on" else "off"}" to RiskLevel.LOW
            is Action.SystemPanel -> "${if (action.bluetooth) "Bluetooth" else "Wi-Fi"} settings" to RiskLevel.LOW
            Action.Downloads -> "Downloads" to RiskLevel.LOW
            is Action.Play -> "Play: ${action.query}" to RiskLevel.LOW
            is Action.Share -> "Share: ${action.text}" to RiskLevel.EXTERNAL
            is Action.Navigate -> "${action.app} lo ${action.destination}" to RiskLevel.LOW
            is Action.OpenChat -> if (action.message == null) {
                "WhatsApp chat: ${action.chat}" to RiskLevel.LOW
            } else {
                "WhatsApp chat: ${action.chat}, draft: ${action.message}" to RiskLevel.EXTERNAL
            }
            Action.Back -> "Back" to RiskLevel.LOW
            is Action.Scroll -> (if (action.forward) "Scroll down" else "Scroll up") to RiskLevel.LOW
        }
        val permissions = if (action is Action.Timer || action is Action.Alarm) {
            listOf("com.android.alarm.permission.SET_ALARM")
        } else {
            emptyList()
        }
        // Only things that reach another person need a tap; the dialer and SMS screens need a second one there.
        return ActionProposal(++nextId, action, summary, risk, permissions, confirm)
    }
}
