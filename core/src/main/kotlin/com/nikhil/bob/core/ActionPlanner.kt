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
            else -> return null
        }
        return propose(action)
    }

    private fun propose(action: Action): ActionProposal {
        val (summary, risk) = when (action) {
            is Action.OpenApp -> "Open app: ${action.name}" to RiskLevel.LOW
            is Action.Timer -> "Timer: ${action.seconds / 60}m ${action.seconds % 60}s" to RiskLevel.REVERSIBLE
            is Action.Alarm -> "Alarm: %d:%02d".format(action.hour, action.minute) to RiskLevel.REVERSIBLE
            is Action.Dial -> "Dialer: ${action.number}" to RiskLevel.EXTERNAL
            is Action.Sms -> "SMS to ${action.number}: ${action.body}" to RiskLevel.EXTERNAL
            is Action.Share -> "Share: ${action.text}" to RiskLevel.EXTERNAL
        }
        val permissions = if (action is Action.Timer || action is Action.Alarm) {
            listOf("com.android.alarm.permission.SET_ALARM")
        } else {
            emptyList()
        }
        // Milestone 1 confirms everything, including low-risk actions.
        return ActionProposal(++nextId, action, summary, risk, permissions, requiresConfirmation = true)
    }
}
