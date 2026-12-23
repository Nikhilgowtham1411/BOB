package com.nikhil.bob.core

/** Telugu script to casual Latin (Tanglish). Non-Telugu characters pass through. */
object Transliterator {
    private val vowels = mapOf(
        'అ' to "a", 'ఆ' to "aa", 'ఇ' to "i", 'ఈ' to "ee", 'ఉ' to "u", 'ఊ' to "oo", 'ఋ' to "ru",
        'ఎ' to "e", 'ఏ' to "e", 'ఐ' to "ai", 'ఒ' to "o", 'ఓ' to "o", 'ఔ' to "au",
    )
    private val signs = mapOf(
        'ా' to "aa", 'ి' to "i", 'ీ' to "ee", 'ు' to "u", 'ూ' to "oo", 'ృ' to "ru",
        'ె' to "e", 'ే' to "e", 'ై' to "ai", 'ొ' to "o", 'ో' to "o", 'ౌ' to "au",
    )
    private val consonants = mapOf(
        'క' to "k", 'ఖ' to "kh", 'గ' to "g", 'ఘ' to "gh", 'ఙ' to "n",
        'చ' to "ch", 'ఛ' to "chh", 'జ' to "j", 'ఝ' to "jh", 'ఞ' to "n",
        'ట' to "t", 'ఠ' to "th", 'డ' to "d", 'ఢ' to "dh", 'ణ' to "n",
        'త' to "th", 'థ' to "th", 'ద' to "d", 'ధ' to "dh", 'న' to "n",
        'ప' to "p", 'ఫ' to "ph", 'బ' to "b", 'భ' to "bh", 'మ' to "m",
        'య' to "y", 'ర' to "r", 'ఱ' to "r", 'ల' to "l", 'ళ' to "l", 'వ' to "v",
        'శ' to "sh", 'ష' to "sh", 'స' to "s", 'హ' to "h",
    )
    private const val VIRAMA = '్'
    private const val ANUSVARA = 'ం'

    fun toLatin(text: String): String {
        val out = StringBuilder()
        text.forEachIndexed { i, c ->
            val next = text.getOrNull(i + 1)
            when {
                c in consonants -> {
                    out.append(consonants[c])
                    if (next != VIRAMA && next !in signs) out.append('a')
                }
                c in vowels -> out.append(vowels[c])
                // Casual spelling shortens a word-final long a: "elaa" -> "ela".
                c == 'ా' && next?.let { it in '\u0C00'..'\u0C7F' } != true -> out.append('a')
                c in signs -> out.append(signs[c])
                c == ANUSVARA -> out.append(if (next != null && next in "పఫబభమ") "m" else if (next in consonants) "n" else "m")
                c == 'ః' -> out.append('h')
                c == VIRAMA || c == '\u200c' || c == '\u200d' -> Unit
                c in '౦'..'౯' -> out.append(c - '౦')
                else -> out.append(c)
            }
        }
        return out.toString()
    }
}
