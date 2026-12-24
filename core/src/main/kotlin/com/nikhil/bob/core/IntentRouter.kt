package com.nikhil.bob.core

/** Deterministic intent and slot extraction. It only reads text; it never acts. */
class IntentRouter {
    private val phone = Regex("(?<!\\d)\\+?\\d[\\d -]{4,16}\\d(?!\\d)")

    fun phoneNumber(text: String) = phone.find(text)?.value?.filter { it.isDigit() || it == '+' }

    fun durationSeconds(text: String): Int? {
        val units = Regex("(\\d+) ?(seconds?|secs?|sekan\\w*|minutes?|mins?|nimish\\w*|nimush\\w*|hours?|hrs?|gant\\w*)")
        val total = units.findAll(text).sumOf { m ->
            val u = m.groupValues[2]
            (m.groupValues[1].toLongOrNull() ?: 0L).coerceAtMost(86_400) * when {
                u.startsWith("s") -> 1
                u.startsWith("h") || u.startsWith("g") -> 3600
                else -> 60
            }
        }
        return total.takeIf { it in 1..86_400 }?.toInt()
    }

    /** Returns "H:MM" in 24-hour form. */
    fun clockTime(text: String): String? {
        val m = Regex("(?<!\\d)(\\d{1,2})(?:[:.](\\d{2}))? ?(am|pm)?(?!\\d)").find(text) ?: return null
        var hour = m.groupValues[1].toInt()
        val minute = m.groupValues[2].ifEmpty { "0" }.toInt()
        if (hour > 23 || minute > 59) return null
        val pm = m.groupValues[3] == "pm" || has(text, "saayantram|sayantram|raatri|ratri|night|evening|madhyahnam")
        val am = m.groupValues[3] == "am" || has(text, "poddunna|podduna|udayam|morning")
        if (pm && hour < 12) hour += 12
        if (am && hour == 12) hour = 0
        return "%d:%02d".format(hour, minute)
    }

    private fun has(t: String, words: String) = Regex("\\b(?:$words)\\b").containsMatchIn(t)

    private fun result(type: IntentType, slots: Map<String, String?> = emptyMap(), vararg required: String): IntentResult {
        val filled = slots.mapNotNull { (k, v) -> v?.takeIf { it.isNotBlank() }?.let { k to it } }.toMap()
        return IntentResult(type, 0.9f, filled, required.filterNot { it in filled })
    }

    fun route(n: Normalized): IntentResult {
        val t = n.text
        if (t.isEmpty()) return IntentResult(IntentType.UNKNOWN, 0f)
        // Negation and "should I?" are decided before any action pattern.
        memory(n)?.let { return it }
        // A message body may contain "vaddu" or "don't" without cancelling the message.
        numberedMessage(n)?.let { return it }
        Commanding.message(n)?.let { return it }
        Commanding.device(n)?.let { return it }
        if (n.negated) return result(IntentType.CANCEL)
        if (n.asksAdvice) return result(IntentType.ADVICE)
        if (has(t, "explain|gurinchi")) return result(IntentType.UNSUPPORTED, mapOf("what" to "explain"))
        return action(n) ?: status(t) ?: talk(t) ?: IntentResult(IntentType.UNKNOWN, 0.2f)
    }

    private fun numberedMessage(n: Normalized): IntentResult? {
        if (n.asksAdvice || !has(n.text, "sms|message")) return null
        val number = phone.find(n.text) ?: return null
        val before = n.text.substring(0, number.range.first)
        val after = n.text.substring(number.range.last + 1).trim().removePrefix("ki ")
        val onlyRefusal = after.split(" ").size <= 2 && LanguageNormalizer.normalize(after).negated
        if (!has(before, "sms|message") || LanguageNormalizer.normalize(before).negated || onlyRefusal) return null
        return message(n)
    }

    private fun memory(n: Normalized): IntentResult? {
        val t = n.text
        if (has(t, "(anni|antha|all|everything|memory) .*(marchipo+|forget|delete|clear)|forget everything")) {
            return if (n.negated) result(IntentType.CANCEL) else result(IntentType.FORGET_MEMORY)
        }
        if (has(t, "(em|enti) (gurthu|gurtu)\\w*|what do you remember|gurthunnavi|memory lo em \\w+")) return result(IntentType.SHOW_MEMORY)
        val cue = Regex("\\b(?:gurthu ?pettuko(?:ndi)?|gurtu ?pettuko(?:ndi)?|remember(?: chesuko| that)?)\\b", RegexOption.IGNORE_CASE)
        if (!cue.containsMatchIn(n.original)) return null
        if (has(n.text, "(dont|don't|do not|never) remember|(remember|pettuko) (vaddu|cancel)")) return result(IntentType.CANCEL)
        val fact = cue.replace(n.original, "").trim(' ', ',', ':', '-', '.').takeUnless { it.lowercase() in setOf("", "idi", "adi", "this") }
        return result(IntentType.SAVE_MEMORY, mapOf("fact" to fact), "fact")
    }

    private fun action(n: Normalized): IntentResult? {
        val t = n.text
        inApp(n)?.let { return it }
        // "busy ga unna, important aithe message cheyamanu" is a status, not a message to send.
        if (phoneNumber(t) == null && !has(t, "reply|riplai|draft")) status(t)?.let { return it }
        if (has(t, "timer")) return result(IntentType.TIMER, mapOf("seconds" to durationSeconds(t)?.toString()), "seconds")
        if (has(t, "alarm")) return result(IntentType.ALARM, mapOf("time" to clockTime(t)), "time")
        if (has(t, "remind|reminder|gurthu chey")) return result(IntentType.UNSUPPORTED, mapOf("what" to "reminder"))
        if (has(t, "lock|bluetooth|wi-?fi|close chey")) return result(IntentType.UNSUPPORTED, mapOf("what" to "system"))
        if (has(t, "(reply|riplai) .*(draft|ivvu|ready|prepare)|draft (chey|reply|prepare)|message draft")) {
            // "busy ani reply ivvu" names the status to use for this one draft.
            val named = when {
                has(t, "busy ani") -> Status.BUSY
                has(t, "work (lo )?ani|work lo unna\\w* ani") -> Status.WORK
                has(t, "(nidra|sleep)\\w* ani") -> Status.SLEEP
                has(t, "charging (lo )?ani") -> Status.CHARGING
                else -> null
            }
            return result(IntentType.DRAFT_REPLY, mapOf("status" to named?.name))
        }
        if (has(t, "andariki|everyone|bulk")) return result(IntentType.UNSUPPORTED, mapOf("what" to "bulk"))
        if (has(t, "sms|message")) return message(n)
        if (has(t, "call|dial|phone chey")) {
            if (has(t, "whatsapp|video")) return result(IntentType.UNSUPPORTED, mapOf("what" to "whatsapp_call"))
            val number = phoneNumber(t)
            val person = if (number == null) Commanding.callee(t) else null
            return result(IntentType.CALL, mapOf("to" to (number ?: person)), "to")
        }
        val verb = "(?:open|teruvu)(?: chey| chesi)?"
        val app = (Regex("^$verb (.+)$").find(t) ?: Regex("^(.+?) $verb$").find(t))?.groupValues?.get(1)
            ?.removePrefix("the ")
        // Two "open"s means two steps, not one long app name.
        if (app != null && "open" in app.split(' ')) return null
        if (app != null || t == "open chey" || t == "open chesi" || t == "open") return result(IntentType.OPEN_APP, mapOf("app" to app), "app")
        return null
    }

    /** Commands about what happens inside an app. */
    private fun inApp(n: Normalized): IntentResult? {
        val t = n.text
        if (Regex("^(?:(?:back|venakki|venakku)(?: ki)?(?: (?:po|vellu|ra))?|go back)$").matches(t)) return result(IntentType.BACK)
        Regex("^(?:(next|taruvata|tarvatha|previous) (?:reel|video|short)s?(?: ki po| chupinchu| pettu)?|scroll(?: (down|up|chey|kindaki|paiki))?|(kindaki|paiki) (?:po|scroll chey))$")
            .find(t)?.let { m ->
                val back = m.groupValues.any { it == "previous" || it == "up" || it == "paiki" }
                return result(IntentType.SCROLL, mapOf("direction" to if (back) "up" else "down"))
            }
        val apps = Destinations.byApp.keys.joinToString("|")
        val places = Destinations.words.keys.joinToString("|")
        Regex("^(?:open )?(?:($apps) (?:lo |open chesi )?)?(?:the )?($places)(?: (?:tab|section|page))?(?: (?:loki|ki|lo))?(?: (?:po|vellu|vellandi|open chey|chupinchu|pettu))?$")
            .find(t)?.let { m ->
                val place = Destinations.words.getValue(m.groupValues[2])
                val app = m.groupValues[1].ifEmpty {
                    if (m.groupValues[2] in directWords) "instagram" else Destinations.defaultApp[place]
                }
                return result(IntentType.NAVIGATE, mapOf("app" to app, "destination" to place), "app")
            }
        return compoundNavigate(t) ?: chat(n)
    }

    private val directWords = setOf("dm", "dms")
    private val goWords = setOf("open", "po", "vellu", "vellandi", "go", "check", "chupinchu", "chudu", "chudali")
    private val fillerWords = setOf(
        "chey", "lo", "loki", "ki", "the", "my", "na", "naa", "and", "then", "taruvata", "tarvatha", "tarvata",
        "ani", "adi", "to", "in", "on", "please", "pls", "now", "tab", "section", "page", "pettu", "chesi",
    )
    // Why the user wants to go there; it does not change where to go.
    private val reason = Regex(" (?:i (?:want|need) to (?:check|see|read)|i wanna (?:check|see|read)|to (?:check|see) who|who (?:texts|texted|messaged))\\b.*$")

    /**
     * "instagram open chey dms open chey": several steps that lead to one place. Every word must be
     * understood, so a sentence that also asks to send or write something is not treated as navigation.
     */
    private fun compoundNavigate(t: String): IntentResult? {
        val words = reason.replace(t, "").split(' ')
        val apps = words.filter { it in Destinations.byApp }.toSet()
        val places = words.mapNotNull { Destinations.words[it] }.toSet()
        if (apps.size > 1 || places.size != 1 || words.none { it in goWords }) return null
        val known = goWords + fillerWords + apps + Destinations.words.keys
        if (words.any { it !in known }) return null
        val place = places.single()
        val app = apps.singleOrNull()
            ?: if (words.any { it in directWords }) "instagram" else Destinations.defaultApp[place]
        if (app != null && place !in Destinations.byApp.getValue(app)) return null
        return result(IntentType.NAVIGATE, mapOf("app" to app, "destination" to place), "app")
    }

    /** "WhatsApp lo personal notes ani untadi, adi open chesi hi cheppu". */
    private fun chat(n: Normalized): IntentResult? {
        val m = Regex("^whatsapp (?:lo|loni) (.+?)(?: ani unt\\w+| ani undi)?(?: chat)?(?: adi)? open (?:chesi|chey)(?: (.*))?$")
            .find(n.text) ?: return null
        val tail = m.groupValues[2].removePrefix("and ").trim()
        // "say / cheppu / pampu" sends; "type chey / rayi" only writes a draft.
        val sends = tail.startsWith("say ") || Regex("(?:cheppu|pampu|pettu)$").containsMatchIn(tail)
        val message = when {
            tail.startsWith("say ") -> tail.removePrefix("say ")
            else -> Regex("^(.+?) (?:ani )?(?:cheppu|pampu|pettu|type chey|rayi)$").find(tail)?.groupValues?.get(1)
        }
        // Restore the user's own capitalisation for the draft.
        val asTyped = message?.let {
            val at = n.original.lowercase().lastIndexOf(it)
            if (at >= 0) n.original.substring(at, at + it.length) else it
        }
        return result(IntentType.CHAT, mapOf("chat" to m.groupValues[1], "message" to asTyped, "send" to sends.toString()), "chat")
    }

    private fun message(n: Normalized): IntentResult {
        val found = phone.find(n.original)
        val after = found?.let { n.original.substring(it.range.last + 1) }
            ?: n.original.substringAfter(':', "")
        val body = after.trim().removePrefix("ki ").removePrefix(":").trim()
        val channel = if (has(n.text, "whatsapp")) "WHATSAPP" else if (has(n.text, "sms")) "SMS" else null
        return result(IntentType.MESSAGE, mapOf("to" to phoneNumber(n.original), "body" to body, "channel" to channel), "to", "body")
    }

    private fun status(t: String): IntentResult? {
        // Charging is checked alone: it never implies sleep.
        val status = when {
            has(t, "nidrapotunna\\w*|padukuntunna\\w*|padukunta|sleeping") -> Status.SLEEP
            has(t, "(busy|tintunna)\\b.*\\b(unna|unnanu|ani status)|^(busy|tintunnanu?|i am busy)") -> Status.BUSY
            has(t, "(work|office|chaduvu)\\w* lo unna\\w*|focus mode|studying") -> Status.WORK
            has(t, "charging (lo )?(pettanu|petta|undi)") -> Status.CHARGING
            has(t, "free ga unna\\w*|free ayyanu|lechanu|i am free|i am back|available") -> Status.FREE
            else -> return null
        }
        return result(IntentType.SET_STATUS, mapOf("status" to status.name))
    }

    private fun talk(t: String): IntentResult? {
        val topic = when {
            has(t, "help|em cheyagalav|em chestav|what can you do") -> return result(IntentType.HELP)
            has(t, "time entha|enta time|entha time|what time|what is the time|time cheppu") -> return result(IntentType.TIME)
            has(t, "ela unna\\w*|unava|unnava|how are you|are you there") -> "how"
            has(t, "bagunna\\w*|baagunna\\w*") -> "good"
            has(t, "bore|boar|tired|alasipoy\\w*|sad|baadha\\w*|badha\\w*") -> "low"
            has(t, "thanks|thank you|thank yoo") -> "thanks"
            has(t, "nee peru|who are you|nuvvu evaru") -> "name"
            has(t, "^(hi|hai|hello|hey|halo|namaste|namaskaram)|good (morning|evening)") -> return result(IntentType.GREETING)
            else -> return null
        }
        return result(IntentType.SMALL_TALK, mapOf("topic" to topic))
    }
}
