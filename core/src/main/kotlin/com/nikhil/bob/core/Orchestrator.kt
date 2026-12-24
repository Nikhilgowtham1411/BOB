package com.nikhil.bob.core

import java.util.Calendar

/** The one pipeline shared by text and voice. Not thread-safe; call it from one thread. */
class AssistantOrchestrator(
    private val memory: MemoryRepository,
    private var status: () -> Status,
    private val setStatus: (Status) -> Unit,
    private val responses: ResponseEngine = RuleResponseEngine(),
    private val clock: () -> Calendar = Calendar::getInstance,
    /** Null means the contacts permission is missing. */
    private val contacts: () -> List<Contact>? = { emptyList() },
    private val defaultChannel: () -> Channel = { Channel.SMS },
) {
    private val router = IntentRouter()
    private val planner = ActionPlanner()
    val session = SessionController()

    var pending: ActionProposal? = null
        private set
    private var waiting: IntentResult? = null
    private var lastApp: String? = null
    /** Who was last called or messaged (name to number) and what was sent. */
    private var lastContact: Pair<String, String>? = null
    private var lastBody: String? = null
    private var choosing: Pair<IntentResult, List<Contact>>? = null
    private var turnId = 0L
    private var fromModel = false

    /** [suggested] marks a command worded by the model: calls and messages from it wait for a tap. */
    fun handle(input: UserInput, suggested: Boolean = false): AssistantTurn {
        session.on(SessionEvent.INPUT)
        turnId++
        val n = LanguageNormalizer.normalize(input.text)
        val previous = waiting
        val proposed = pending
        // A new turn always makes an older unconfirmed proposal stale.
        pending = null
        waiting = null
        val options = choosing
        choosing = null
        // Answers to a question about a model's command stay suggestions.
        fromModel = suggested || (fromModel && (previous != null || options != null))
        if (options != null) {
            pick(input.text, options.second)?.let { return finish(chosen(options.first, it), input) }
        }

        // "5 kaadu 15 minutes": keep what follows the last correction word.
        val corrected = n.text.substringAfterLast(" kaadu ", "")
        if (corrected.isNotEmpty() && !n.negated) {
            val old = previous ?: proposed?.let { intentOf(it.action) }
            if (old != null) fill(old.copy(missingFields = editable(old)), corrected, corrected)?.let { return finish(it, input) }
        }

        var intent = router.route(n)
        if (intent.intent == IntentType.CANCEL) {
            val had = previous != null || proposed != null || options != null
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
        val required = when (intent.intent) {
            IntentType.OPEN_APP -> listOf("app")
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
        IntentType.CALL -> listOf("to")
        else -> intent.missingFields
    }

    private fun intentOf(action: Action): IntentResult? = when (action) {
        is Action.Timer -> IntentResult(IntentType.TIMER, 0.9f, mapOf("seconds" to "${action.seconds}"))
        is Action.Alarm -> IntentResult(IntentType.ALARM, 0.9f, mapOf("time" to "%d:%02d".format(action.hour, action.minute)))
        is Action.Call -> IntentResult(IntentType.CALL, 0.9f, mapOf("to" to action.number))
        else -> null
    }

    /** Fills the first missing field from a bare answer, or returns null if the text is not one. */
    private fun fill(intent: IntentResult, text: String, original: String): IntentResult? {
        val field = intent.missingFields.firstOrNull() ?: return null
        val value = when (field) {
            "to" -> router.phoneNumber(text) ?: original.removeSuffix(" ki").takeIf { it.split(' ').size <= 4 }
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
        intent.slots["app"]?.let { lastApp = it }
        if (intent.intent == IntentType.CHAT) lastApp = "whatsapp"

        if (intent.requiresClarification) {
            waiting = intent
            return say(responses.clarify(intent))
        }
        if (intent.intent == IntentType.MESSAGE || intent.intent == IntentType.CALL) {
            val name = intent.slots["name"]
            return if (name != null) complete(intent, name, intent.slots.getValue("number")) else reach(intent)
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
                val proposal = planner.plan(intent, status(), defaultChannel())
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

    private val pronouns = setOf(
        "him", "her", "them", "same person", "same", "vaadi", "vaadiki", "vadiki", "aame", "aameki", "ameki", "atani", "ataniki", "ayanaki",
    )

    /** Turns "who" into a number: a pronoun, a typed number or a contact. Asks when unsure. */
    private fun reach(request: IntentResult): AssistantTurn {
        var intent = request
        intent.slots["rest"]?.let { rest ->
            intent = split(intent, rest) ?: return needContacts()
            if (intent.requiresClarification) {
                waiting = intent
                return say(responses.clarify(intent))
            }
        }
        if (intent.slots["body"] == "same") {
            val body = lastBody
                ?: return say(Line("Mundu ye message pampaledu. Em pampalo cheppu.", "ఏం పంపాలో చెప్పు."))
            intent = intent.copy(slots = intent.slots + ("body" to body))
        }
        val to = intent.slots.getValue("to").trim()
        if (to.lowercase() in pronouns) {
            val last = lastContact ?: run {
                waiting = intent.copy(slots = intent.slots - "to", missingFields = listOf("to"))
                return say(Line("Evariki? Peru cheppu.", "ఎవరికి?"))
            }
            return complete(intent, last.first, last.second)
        }
        val number = router.phoneNumber(to)
        if (number != null && to.none(Char::isLetter)) return complete(intent, number, number)
        val all = contacts() ?: return needContacts()
        val found = ContactMatcher.find(to, all)
        return when {
            found.isEmpty() -> say(Line("\"$to\" contacts lo dorakaledu. Saved peru leda number cheppu.", "ఆ పేరు కాంటాక్ట్స్ లో లేదు.")).also {
                waiting = intent.copy(slots = intent.slots - "to", missingFields = listOf("to"))
            }
            found.size == 1 -> complete(intent, found.single().name, found.single().number)
            else -> {
                val shown = found.take(5)
                choosing = intent to shown
                val labels = shown.map(::label)
                say(Line("Evaru?\n" + labels.mapIndexed { i, l -> "${i + 1}. $l" }.joinToString("\n"), "ఎవరు?")).copy(choices = labels)
            }
        }
    }

    private fun needContacts() = say(
        Line("Contacts permission ivvu, peru tho vethukutha. Contacts phone lone untayi.", "కాంటాక్ట్స్ పర్మిషన్ కావాలి."),
    ).copy(permission = "contacts")

    /** "Rahul Kumar I'll be late": the longest leading words that name a contact are the recipient. */
    private fun split(intent: IntentResult, rest: String): IntentResult? {
        val words = rest.split(' ')
        var size = 1
        if (words[0].lowercase() !in pronouns) {
            val all = contacts() ?: return null
            size = (minOf(3, words.size - 1) downTo 1)
                .firstOrNull { ContactMatcher.find(words.take(it).joinToString(" "), all).isNotEmpty() } ?: 1
        }
        val to = words.take(size).joinToString(" ").trimEnd(',', ':')
        val body = words.drop(size).joinToString(" ").replace(Regex("^(?:that|saying|ki|:)\\s+", RegexOption.IGNORE_CASE), "").trim()
        val slots = intent.slots - "rest" + ("to" to to) + if (body.isEmpty()) emptyMap() else mapOf("body" to body)
        return intent.copy(slots = slots, missingFields = if (body.isEmpty()) listOf("body") else emptyList())
    }

    private fun label(c: Contact) =
        listOf(c.name, c.type, "••" + c.number.filter(Char::isDigit).takeLast(4)).filter { it.isNotBlank() }.joinToString(" · ")

    /** Understands a tapped label, "2", "second one", or a fuller name. */
    private fun pick(text: String, options: List<Contact>): Contact? {
        val t = text.trim().lowercase()
        options.firstOrNull { label(it).lowercase() == t }?.let { return it }
        val index = when (t) {
            "1", "first", "first one", "modatidi", "okati" -> 0
            "2", "second", "second one", "rendodi", "rendu" -> 1
            "3", "third", "third one", "moododi", "moodu" -> 2
            "4" -> 3
            "5" -> 4
            else -> null
        }
        if (index != null) return options.getOrNull(index)
        return ContactMatcher.find(t, options).singleOrNull()
    }

    private fun chosen(intent: IntentResult, c: Contact) =
        intent.copy(slots = intent.slots + ("name" to c.name) + ("number" to c.number) - "rest")

    private fun complete(intent: IntentResult, name: String, number: String): AssistantTurn {
        val done = intent.copy(slots = intent.slots + ("name" to name) + ("number" to number))
        val proposal = planner.plan(done, status(), defaultChannel()) ?: return say(responses.chat(intent, 0, 0))
        return offer(proposal)
    }

    /** Runs the model's wording of what the owner meant for turn [forTurn]. Null means it was not usable. */
    fun acceptCommand(forTurn: Long, command: String): AssistantTurn? {
        if (forTurn != turnId) return null
        val turn = handle(UserInput(command), suggested = true)
        return turn.takeUnless { it.needsModel }
    }

    private fun offer(proposal: ActionProposal): AssistantTurn {
        val p = if (fromModel && proposal.riskLevel == RiskLevel.EXTERNAL) proposal.copy(requiresConfirmation = true) else proposal
        pending = p
        when (val a = p.action) {
            is Action.Send -> {
                lastContact = a.name to a.number
                lastBody = a.body
            }
            is Action.Call -> lastContact = a.name to a.number
            else -> Unit
        }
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
        val ok = result.status == ActionStatus.DONE || result.status == ActionStatus.HANDED_OFF
        session.on(if (ok) SessionEvent.EXECUTED else SessionEvent.FAILED)
        return say(Line(result.summary, if (ok) "అయిపోయింది." else "అది అవ్వలేదు."))
    }

    fun cancel() {
        pending = null
        waiting = null
        choosing = null
        session.on(SessionEvent.STOP)
    }
}
