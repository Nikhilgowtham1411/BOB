package com.nikhil.bob.core

/**
 * [original] keeps names and message bodies exactly as said (Telugu script transliterated).
 * [text] is lowercase with spelling variants folded, used only to understand intent.
 */
data class Normalized(val original: String, val text: String, val negated: Boolean, val asksAdvice: Boolean)

object LanguageNormalizer {
    private val variants = listOf(
        "cheyyi|cheyi|chei|cheyyandi|cheyandi|cheyy|chedy|chesy|chye" to "chey",
        "opan|oapen|opn|opne|oepn|opem|oprn|ope|opeen" to "open",
        "instgram|instagarm|instagam|intagram|instragram|instagrm" to "instagram",
        "watsap|whatsap|whatsup|wathsapp" to "whatsapp",
        "yutube|youtbe|utube|you tube" to "youtube",
        "kaal" to "call",
        "taimar" to "timer",
        "alaaram|alaram" to "alarm",
        "bijee|bizee" to "busy",
        "vadhu|vaddhu|oddu|oddhu" to "vaddu",
        "mesej|mesaj|msg" to "message",
        "vaatsaap|vaatsap|vatsap|watsapp|whats app" to "whatsapp",
        "instaagraam|insta" to "instagram",
        "yootyoob|yootyub|youtub" to "youtube",
        "adhi|daanni|dhaanni|daanini" to "adi",
    ).map { (from, to) -> Regex("(?<![\\p{L}\\p{N}])(?:$from)(?![\\p{L}\\p{N}])") to to }

    // Explicit verb stems: a bare "-aku" suffix would also match "naaku".
    private val negation = Regex(
        "\\b(?:(?:chey+|chay|pett|pamp|chepp|ches|teruv)(?:aku|akandi|oddu|avaddu)|vaddu|cancel|aapu|aapey|aagu|stop|dont|don't|do not|never|cheppaledu|avasaram ledu)\\b",
    )
    private val advice = Regex("\\b(?:(?:chey+|pett|pamp)(?:ala|aala|alaa)|should i)\\b")

    fun normalize(input: String): Normalized {
        val original = Transliterator.toLatin(input).trim()
        var text = original.lowercase().replace('’', '\'')
            .replace(Regex("[,;!?]|\\.(?!\\d)"), " ")
        for ((pattern, replacement) in variants) text = pattern.replace(text, replacement)
        text = text.replace(Regex("\\s+"), " ").trim()
        return Normalized(original, text, negation.containsMatchIn(text), advice.containsMatchIn(text))
    }
}
