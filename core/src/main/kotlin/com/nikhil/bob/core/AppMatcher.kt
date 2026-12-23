package com.nikhil.bob.core

/** Matches a spoken or typed app name against installed app labels. */
object AppMatcher {
    private fun norm(s: String) = Transliterator.toLatin(s).lowercase()
        .filter { it.isLetterOrDigit() }.replace('w', 'v').replace(Regex("(.)\\1+"), "$1")

    private val aliases = mapOf(
        "vatsap" to "WhatsApp", "yotyob" to "YouTube", "kemera" to "Camera", "insta" to "Instagram",
        "phon" to "Phone", "galari" to "Gallery", "krom" to "Chrome",
    )

    /** Returns the index of the best label, or null when nothing is a safe match. */
    fun best(query: String, labels: List<String>): Int? {
        val q = norm(query).let { n -> aliases[n]?.let(::norm) ?: n }
        if (q.isEmpty()) return null
        val normed = labels.map(::norm)
        normed.indexOf(q).takeIf { it >= 0 }?.let { return it }
        if (q.length < 3) return null
        // A partial name is only accepted when it points to exactly one app.
        return normed.indices.filter { normed[it].contains(q) }.singleOrNull()
    }
}
