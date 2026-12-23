package com.nikhil.bob.core

/** User-approved facts and the pause switch. The app persists this encrypted. */
interface MemoryRepository {
    val paused: Boolean
    fun items(): List<MemoryItem>
    fun add(value: String, source: Source, createdAt: Long)
    fun update(id: Long, value: String)
    fun delete(id: Long)
    fun clear()
}

class InMemoryRepository(initial: List<MemoryItem> = emptyList(), override var paused: Boolean = false) : MemoryRepository {
    private var list = initial

    override fun items() = list

    override fun add(value: String, source: Source, createdAt: Long) {
        if (paused) return
        val id = (list.maxOfOrNull { it.id } ?: 0) + 1
        list = list + MemoryItem(id, value, source = source, createdAt = createdAt)
    }

    override fun update(id: Long, value: String) {
        list = list.map { if (it.id == id) it.copy(value = value) else it }
    }

    override fun delete(id: Long) {
        list = list.filterNot { it.id == id }
    }

    override fun clear() {
        list = emptyList()
    }
}
