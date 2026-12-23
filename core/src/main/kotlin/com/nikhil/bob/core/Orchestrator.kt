package com.nikhil.bob.core

import java.util.Calendar

/** The one pipeline shared by text and voice. Not thread-safe; call it from one thread. */
class AssistantOrchestrator(
    private val memory: MemoryRepository,
    private var status: () -> Status,
    private val setStatus: (Status) -> Unit,
    private val responses: ResponseEngine = RuleResponseEngine(),
    private val clock: () -> Calendar = Calendar::getInstance,
) {
    private val router = IntentRouter()
    private val planner = ActionPlanner()
    val session = SessionController()

    var pending: ActionProposal? = null
        private set
    private var waiting: IntentResult? = null
    private var lastApp: String? = null
    private var lastNumber: String? = null
    private var lastPerson: String? = null
    private var turnId = 0L

    fun handle(input: UserInput): AssistantTurn {
        session.on(SessionEvent.INPUT)
        turnId++
        val n = LanguageNormalizer.normalize(input.text)
        val previous = waiting
        val proposed = pending
        // A new turn always makes an older unconfirmed proposal stale.
        pending = null
        waiting = null

        // "5 kaadu 15 minutes": keep what follows the last correction word.
        val corrected = n.text.substringAfterLast(" kaadu ", "")
        if (corrected.isNotEmpty() && !n.negated) {
            val old = previous ?: proposed?.let { intentOf(it.action) }
            if (old != null) fill(old.copy(missingFields = editable(old)), corrected, corrected)?.let { return finish(it, input) }
        }

        var intent = router.route(n)
        if (intent.intent == IntentType.CANCEL) {
            val had = previous != null || proposed != null
            return say(
                if (had) Line("Sare, cancel chesa.", "సరే, క్యాన్సల్ చేశా.") else Line("Sare, emi cheyyanu.", "సరే, ఏమీ చెయ్యను."),
            )
        }
        if (proposed != null && n.text in setOf("yes", "avunu", "sare", "ok", "confirm", "haa")) {
            pending = proposed
            return confirmFirst(proposed, Line("Confirm button nokku.", "కన్ఫర్మ్ బటన్ నొక్కు."))
        }
        if (previous != null && intent.intent == IntentType.UNKNOWN) {
            fill(previous, n.text, n.original)?.let { return finish(it, input) }
        }
        intent = followUp(intent, n.text)
        val turn = finish(intent, input)
        val weak = intent.intent in setOf(
            IntentType.UNKNOWN, IntentType.SMALL_TALK, IntentType.GREETING, IntentType.ADVICE,
        ) || (intent.intent == IntentType.UNSUPPORTED && intent.slots["what"] == "explain")
        return turn.copy(needsModel = weak)
    }

    /** "adi open chey", "same person ki call chey". */
    private fun followUp(intent: IntentResult, text: String): IntentResult {
        val s = intent.slots.toMutableMap()
        if (intent.intent == IntentType.OPEN_APP && s["app"] in setOf("adi", "idi", "it", "malli")) {
            lastApp?.let { s["app"] = it } ?: s.remove("app")
        }
        val referring = Regex("\\b(same person|vaadiki|aameki|ataniki|him|her)\\b").containsMatchIn(text)
        val samePerson = s["person"] != null && s["person"] == lastPerson
        if ("number" in intent.missingFields && (referring || samePerson)) lastNumber?.let { s["number"] = it }
        val required = when (intent.intent) {
            IntentType.OPEN_APP -> listOf("app")
            IntentType.CALL -> listOf("number")
            IntentType.MESSAGE -> listOf("number", "body")
            IntentType.NAVIGATE -> {
                // "search ki po" means the app we were just in.
                if (s["app"] == null) {
                    lastApp?.lowercase()?.takeIf { Destinations.byApp[it]?.contains(s["destination"]) == true }
                        ?.let { s["app"] = it }
                }
                listOf("app")
            }
            else -> return intent
        }
        return intent.copy(slots = s, missingFields = required.filterNot(s::containsKey))
    }

    private fun editable(intent: IntentResult) = when (intent.intent) {
        IntentType.TIMER -> listOf("seconds")
        IntentType.ALARM -> listOf("time")
        IntentType.CALL -> listOf("number")
        else -> intent.missingFields
    }

    private fun intentOf(action: Action): IntentResult? = when (action) {
        is Action.Timer -> IntentResult(IntentType.TIMER, 0.9f, mapOf("seconds" to "${action.seconds}"))
        is Action.Alarm -> IntentResult(IntentType.ALARM, 0.9f, mapOf("time" to "%d:%02d".format(action.hour, action.minute)))
        is Action.Dial -> IntentResult(IntentType.CALL, 0.9f, mapOf("number" to action.number))
        else -> null
    }

    /** Fills the first missing field from a bare answer, or returns null if the text is not one. */
    private fun fill(intent: IntentResult, text: String, original: String): IntentResult? {
        val field = intent.missingFields.firstOrNull() ?: return null
        val value = when (field) {
            "number" -> router.phoneNumber(text)
            "seconds" -> (router.durationSeconds(text) ?: router.durationSeconds("$text minutes"))?.toString()
            "time" -> router.clockTime(text)
            "app" -> text
            else -> original
        } ?: return null
        return intent.copy(slots = intent.slots + (field to value), missingFields = intent.missingFields - field)
    }

    private fun finish(intent: IntentResult, input: UserInput): AssistantTurn =
        answer(intent, input).copy(
            private = intent.intent in privateIntents || router.phoneNumber(input.text) != null,
        )

    private fun answer(intent: IntentResult, input: UserInput): AssistantTurn {
        intent.slots["person"]?.let {
            if (it != lastPerson) lastNumber = null
            lastPerson = it
        }
        intent.slots["number"]?.let { lastNumber = it }
        intent.slots["app"]?.let { lastApp = it }
        if (intent.intent == IntentType.CHAT) lastApp = "whatsapp"

        if (intent.requiresClarification) {
            waiting = intent
            return say(responses.clarify(intent))
        }
        val now = clock()
        return when (intent.intent) {
            IntentType.SAVE_MEMORY -> {
                if (memory.paused) {
                    say(Line("Memory pause lo undi, save cheyyaledu.", "మెమరీ పాజ్ లో ఉంది."))
                } else {
                    val fact = intent.slots.getValue("fact")
                    memory.add(fact, input.source, input.timestamp)
                    say(Line("Sare, gurthu pettukunta: $fact", "సరే, గుర్తు పెట్టుకుంటా."))
                }
            }
            IntentType.SHOW_MEMORY -> {
                val items = memory.items()
                if (items.isEmpty()) {
                    say(Line("Inka emi gurthu pettukoledu.", "ఇంకా ఏమీ గుర్తు పెట్టుకోలేదు."))
                } else {
                    say(Line("Naaku gurthunnavi:\n" + items.joinToString("\n") { "• ${it.value}" }, "ఇవి నాకు గుర్తున్నాయి."))
                }
            }
            IntentType.FORGET_MEMORY ->
                say(Line("Anni delete cheyyali ante Settings lo \"Delete all memories\" nokku.", "సెట్టింగ్స్ లో డిలీట్ నొక్కు."))
            IntentType.SET_STATUS -> {
                val value = Status.valueOf(intent.slots.getValue("status"))
                setStatus(value)
                say(Line("Sare, status: ${value.label}.", "సరే, స్టేటస్ మార్చాను."))
            }
            else -> {
                val proposal = planner.plan(intent, status())
                when {
                    proposal != null -> offer(proposal)
                    intent.intent == IntentType.DRAFT_REPLY ->
                        say(Line("Nee status Free lo undi. Mundu \"busy ga unna\" laga cheppu.", "ముందు నీ స్టేటస్ చెప్పు."))
                    else -> say(responses.chat(intent, now[Calendar.HOUR_OF_DAY], now[Calendar.MINUTE]))
                }
            }
        }
    }

    private val privateIntents =
        setOf(IntentType.SAVE_MEMORY, IntentType.SHOW_MEMORY, IntentType.CALL, IntentType.MESSAGE, IntentType.CHAT)

    private fun offer(p: ActionProposal): AssistantTurn {
        pending = p
        return confirmFirst(
            p,
            if (p.requiresConfirmation) {
                Line("${p.summary}\nConfirm chey.", "కన్ఫర్మ్ చెయ్యి.")
            } else {
                Line("Sare: ${p.summary}", "సరే.")
            },
        )
    }

    private fun say(line: Line) = AssistantTurn(line.text, line.speech, session.state, turnId = turnId)

    /** Applies a model's answer to turn [forTurn]. Returns null when the user has moved on. */
    fun acceptModel(forTurn: Long, line: Line, command: ModelCommand?): AssistantTurn? {
        if (forTurn != turnId) return null
        val action = command?.toAction() ?: return say(line)
        val proposal = planner.propose(action, confirm = true)
        pending = proposal
        return confirmFirst(proposal, Line("${line.text}\n${proposal.summary}\nConfirm chey.", line.speech))
    }

    private fun confirmFirst(p: ActionProposal, line: Line): AssistantTurn {
        session.on(SessionEvent.NEEDS_CONFIRMATION)
        return AssistantTurn(line.text, line.speech, session.state, p, turnId)
    }

    /** The only way to obtain an action for execution. A stale or repeated id returns null. */
    fun confirm(proposalId: Long): Action? {
        val p = pending?.takeIf { it.id == proposalId } ?: return null
        pending = null
        session.on(SessionEvent.NEEDS_CONFIRMATION)
        session.on(SessionEvent.CONFIRMED)
        return p.action
    }

    fun report(result: ActionResult): AssistantTurn {
        session.on(if (result.status == ActionStatus.HANDED_OFF) SessionEvent.EXECUTED else SessionEvent.FAILED)
        return say(Line(result.summary, if (result.status == ActionStatus.HANDED_OFF) "ఓపెన్ చేశా." else "అది అవ్వలేదు."))
    }

    fun cancel() {
        pending = null
        waiting = null
        session.on(SessionEvent.STOP)
    }
}
