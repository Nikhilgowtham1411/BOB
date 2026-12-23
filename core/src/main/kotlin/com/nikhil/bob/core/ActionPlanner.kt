package com.nikhil.bob.core

/** Turns a complete intent into a typed proposal. Calls no Android API. */
class ActionPlanner {
    private var nextId = 0L

    fun plan(intent: IntentResult, status: Status): ActionProposal? {
        if (intent.requiresClarification) return null
        val s = intent.slots
        val action = when (intent.intent) {
            IntentType.OPEN_APP -> Action.OpenApp(s.getValue("app"))
            IntentType.CALL -> Action.Dial(s.getValue("number"))
            IntentType.MESSAGE -> Action.Sms(s.getValue("number"), s.getValue("body"))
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
            IntentType.CHAT -> Action.OpenChat(s.getValue("chat"), s["message"])
            IntentType.BACK -> Action.Back
            IntentType.SCROLL -> Action.Scroll(s["direction"] != "up")
            else -> return null
        }
        return propose(action)
    }

    /** [confirm] forces a tap, used for anything a model suggested. */
    fun propose(action: Action, confirm: Boolean = false): ActionProposal {
        val (summary, risk) = when (action) {
            is Action.OpenApp -> "Open app: ${action.name}" to RiskLevel.LOW
            is Action.Timer -> "Timer: ${action.seconds / 60}m ${action.seconds % 60}s" to RiskLevel.REVERSIBLE
            is Action.Alarm -> "Alarm: %d:%02d".format(action.hour, action.minute) to RiskLevel.REVERSIBLE
            is Action.Dial -> "Dialer: ${action.number}" to RiskLevel.EXTERNAL
            is Action.Sms -> "SMS to ${action.number}: ${action.body}" to RiskLevel.EXTERNAL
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
        return ActionProposal(++nextId, action, summary, risk, permissions, confirm || risk == RiskLevel.EXTERNAL)
    }
}
