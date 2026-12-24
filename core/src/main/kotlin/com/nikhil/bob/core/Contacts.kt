package com.nikhil.bob.core

enum class Channel(val label: String) { SMS("SMS"), WHATSAPP("WhatsApp") }

data class Contact(val name: String, val number: String, val type: String = "", val primary: Boolean = false)

/** Finds people by the name the owner said. It never guesses from part of a word. */
object ContactMatcher {
    private fun words(s: String) = Transliterator.toLatin(s).lowercase().replace('w', 'v')
        .split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
        .map { it.replace(Regex("(.)\\1+"), "$1") }

    private val families = listOf(
        listOf("mom", "mummy", "mum", "amma", "maa"),
        listOf("dad", "daddy", "nanna", "naana", "appa"),
    ).map { family -> family.map { words(it).single() } }

    /** Every number of every person who fits, one row per distinct number. */
    fun find(query: String, contacts: List<Contact>): List<Contact> {
        val q = words(query)
        if (q.isEmpty()) return emptyList()
        val family = families.firstOrNull { q.size == 1 && q[0] in it }
        val exact = contacts.filter { words(it.name) == q }
        val found = exact.ifEmpty { family?.let { f -> contacts.filter { words(it.name).singleOrNull() in f } }.orEmpty() }
            .ifEmpty { contacts.filter { c -> words(c.name).containsAll(q) } }
            .ifEmpty { family?.let { f -> contacts.filter { c -> words(c.name).any { it in f } } }.orEmpty() }
        val distinct = found.distinctBy { words(it.name) to it.number.filter(Char::isDigit).takeLast(10) }
        // A number the owner marked as default settles which of one person's numbers to use.
        return distinct.groupBy { words(it.name) }.values.flatMap { rows -> rows.filter { it.primary }.take(1).ifEmpty { rows } }
    }
}
