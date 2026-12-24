package com.nikhil.bob.core

/**
 * Sentences that send a message or control the phone. Every pattern is anchored at the start or the
 * end of the sentence, so "don't send ..." or "... pampaku" never matches.
 */
internal object Commanding {
    private fun rx(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    private const val WA = "(?:whatsapp|whats app|vaatsaap|vaatsap|vatsap|watsapp)"
    private const val MSG = "(?:message|msg|mesej|mesaj|sms|text)"
    private const val KI = "(?: ki |ki )"

    private fun send(to: String?, body: String?, channel: String?, rest: String? = null): IntentResult {
        val slots = listOfNotNull(to?.let { "to" to it }, body?.let { "body" to it }, channel?.let { "channel" to it }, rest?.let { "rest" to it })
            .filter { it.second.isNotBlank() }.toMap()
        val missing = if ("rest" in slots) emptyList() else listOf("to", "body").filterNot(slots::containsKey)
        return IntentResult(IntentType.MESSAGE, 0.95f, slots, missing)
    }

    private fun unsupported(what: String) = IntentResult(IntentType.UNSUPPORTED, 0.9f, mapOf("what" to what))

    fun message(n: Normalized): IntentResult? {
        var o = n.original.trim().trimEnd('.', '!', '?', ' ').replace(rx("^(?:hey |ok )?(?:bob[, ]+)?(?:please |pls )?"), "")
        var channel: String? = null
        fun channelOf(word: String) = if (word.equals("sms", true)) "SMS" else "WHATSAPP"
        rx("^($WA|sms) (?:lo |loni )").find(o)?.let { channel = channelOf(it.groupValues[1]); o = o.removeRange(it.range) }
        rx(" (?:on|in|via|through) ($WA|sms)$").find(o)?.let { channel = channelOf(it.groupValues[1]); o = o.removeRange(it.range) }
        rx("^send (?:an? )?($WA|sms) ").find(o)?.let { channel = channelOf(it.groupValues[1]); o = "send " + o.substring(it.range.last + 1) }

        fun build(to: String?, body: String?): IntentResult? {
            val who = to?.trim(' ', ',', ':')
            var what = body?.trim(' ', ',', ':')
            if (who != null) {
                if (LanguageNormalizer.normalize(who).negated) return IntentResult(IntentType.CANCEL, 0.9f)
                if (rx("\\b(?:andari|andariki|everyone|everybody|all)\\b|^andar").containsMatchIn(who)) return unsupported("bulk")
                if (who.split(' ').size > 4) return null
            }
            if (what != null) {
                if (rx("^$MSG$").matches(what)) what = null
                else if (rx("^(?:the |a |my |naa )?(?:photo|pic|video|file|location|money|dabbulu|paisa)s?$").matches(what)) {
                    return unsupported("attachment")
                }
            }
            return send(who, what, channel)
        }

        // "send the same message to Suresh", "same message Suresh ki pampu"
        val same = "(?:the )?(?:same (?:$MSG|thing)|ade $MSG|adi|ade)(?: kuda)?"
        rx("^(?:send|forward) $same to (.+)$").find(o)?.let { return build(it.groupValues[1], "same") }
        rx("^$same (.+?)$KI(?:kuda )?(?:pampu|pampinchu|send chey+i?)$").find(o)?.let { return build(it.groupValues[1], "same") }
        rx("^(.+?)$KI$same (?:pampu|pampinchu|send chey+i?|cheppu)$").find(o)?.let { return build(it.groupValues[1], "same") }

        rx("^send (?:an? )?$MSG to (.+?)(?: saying| that|:) (.+)$").find(o)?.let { return build(it.groupValues[1], it.groupValues[2]) }
        rx("^send (?:an? )?$MSG to (.+)$").find(o)?.let { return build(it.groupValues[1], null) }
        rx("^(?:send|say) (.+) to (.+)$").find(o)?.let { return build(it.groupValues[2], it.groupValues[1]) }

        // Tanglish: "Rahul ki ... pampu". "cheppu" needs "ani" and "pettu" needs "message", so alarms never match.
        for (ki in listOf(" ki ", "ki ")) {
            rx("^(.+?)$ki(?:$MSG )(?:pampu|pampinchu|pettu|chey+i?)(?:[ :]+(.+))?$").find(o)?.let {
                return build(it.groupValues[1], it.groupValues[2].ifEmpty { null })
            }
            rx("^(.+?)$ki(.+?)(?: ani)?(?: $MSG)? (?:pampu|pampinchu|pampandi|send chey+i?)$").find(o)?.let {
                return build(it.groupValues[1], it.groupValues[2])
            }
            rx("^(.+?)$ki(.+?) ani (?:cheppu|pettu $MSG)$").find(o)?.let { return build(it.groupValues[1], it.groupValues[2]) }
            rx("^(.+?)$ki(.+?) $MSG pettu$").find(o)?.let { return build(it.groupValues[1], it.groupValues[2]) }
        }

        // "tell Rahul I'll be late": where the name ends is decided later, against the contacts.
        rx("^(tell|message|msg|text|$WA) (.+)$").find(o)?.let {
            val rest = it.groupValues[2].trim()
            val first = rest.substringBefore(' ').lowercase()
            if (first in setOf("me", "us", "my", "draft", "reply", "open", "lo", "loni", "chat", "ani")) return null
            if (rx("\\b(?:open|chey|cheyyi|pampu|pettu|cheppu|draft)$").containsMatchIn(rest) || ' ' !in rest) return null
            if (it.groupValues[1].matches(rx(WA))) channel = "WHATSAPP"
            return send(null, null, channel, rest)
        }
        return null
    }

    fun device(n: Normalized): IntentResult? {
        val t = n.text
        fun device(what: String, vararg slots: Pair<String, String>) = IntentResult(IntentType.DEVICE, 0.95f, mapOf("what" to what, *slots))
        val torch = "(?:torch|flash ?light)"
        (Regex("^$torch (on|off|aapu|aapey|veyi|vey|aarpu)(?: chey)?$").find(t) ?: Regex("^(?:turn|switch) (on|off) (?:the )?$torch$").find(t)
            ?: Regex("^(?:turn|switch) (?:the )?$torch (on|off)$").find(t))?.let {
            return device("torch", "on" to (it.groupValues[1] in setOf("on", "veyi", "vey")).toString())
        }
        if (n.negated || n.asksAdvice) return null
        Regex("^(?:(?:turn|switch) (?:on|off) (?:the )?)?(bluetooth|wi ?-?fi)(?: (?:on|off|open|settings))?(?: chey)?$").find(t)?.let {
            return device(if (it.groupValues[1] == "bluetooth") "bluetooth" else "wifi")
        }
        if (Regex("^(?:(?:open|show) )?(?:my |naa )?(?:recent )?downloads?(?: (?:folder|open|chupinchu|chudali))?(?: chey)?$").matches(t)) {
            return device("downloads")
        }
        val play = Regex("^(?:open )?youtube (?:and |lo |open chesi )?(?:play (.+)|(.+?) (?:play chey|pettu))$").find(t)
        if (play != null) return device("play", "query" to play.groupValues.drop(1).first { it.isNotEmpty() }, "app" to "youtube")
        (Regex("^play (.+?)(?: on (youtube))?$").find(t) ?: Regex("^(.+?) play chey$").find(t))?.let {
            return device("play", "query" to it.groupValues[1], "app" to it.groupValues.getOrElse(2) { "" })
        }
        return null
    }

    /** "call Mom", "amma ki call chey". Returns the person, or null. */
    fun callee(t: String): String? {
        if (t.endsWith(" open") || t.endsWith("open chey")) return null
        val name = Regex("^(?:please )?(?:call|dial|phone) (?:to )?(.+?)(?: now)?$").find(t)?.groupValues?.get(1)
            ?: Regex("^(.+?)(?: ki|ki) (?:oka )?(?:call|phone)(?: chey| cheyyi)?$").find(t)?.groupValues?.get(1)
        return name?.removeSuffix(" ki")?.takeIf { it !in setOf("chey", "cheyyi") && it.split(' ').size <= 4 }
    }
}
