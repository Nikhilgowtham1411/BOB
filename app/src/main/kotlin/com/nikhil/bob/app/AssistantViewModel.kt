package com.nikhil.bob.app

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.nikhil.bob.core.ActionProposal
import com.nikhil.bob.core.AssistantOrchestrator
import com.nikhil.bob.core.AssistantTurn
import com.nikhil.bob.core.InMemoryRepository
import com.nikhil.bob.core.MemoryRepository
import com.nikhil.bob.core.SessionEvent
import com.nikhil.bob.core.SessionState
import com.nikhil.bob.core.Source
import com.nikhil.bob.core.UserInput

class AssistantViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)

    var data by mutableStateOf(store.load())
        private set
    var state by mutableStateOf(SessionState.IDLE)
        private set
    var pending by mutableStateOf<ActionProposal?>(null)
        private set
    var notice by mutableStateOf(if (store.unreadable) "Saved data chadavaleka poyanu. Settings lo delete chesthe fresh start." else null)
        private set

    /** Memory rules come from core; this only persists the result. */
    val memory = object : MemoryRepository {
        override val paused get() = data.memoryPaused
        override fun items() = data.memories
        override fun add(value: String, source: Source, createdAt: Long) = change { it.add(value, source, createdAt) }
        override fun update(id: Long, value: String) = change { it.update(id, value) }
        override fun delete(id: Long) = change { it.delete(id) }
        override fun clear() = change { it.clear() }

        private fun change(edit: (InMemoryRepository) -> Unit) {
            val repo = InMemoryRepository(data.memories, data.memoryPaused).also(edit)
            this@AssistantViewModel.update { it.copy(memories = repo.items()) }
        }
    }

    private val assistant = AssistantOrchestrator(memory, { data.status }, { s -> update { it.copy(status = s) } })
    private var handsFree = false
    private val voice = Voice(
        app,
        onListening = { event(SessionEvent.MIC_START) },
        onProcessing = { event(SessionEvent.SPEECH_ENDED) },
        onResult = { send(it, Source.VOICE) },
        onError = { notice = it; handsFree = false; event(SessionEvent.FAILED) },
        onSpoken = { event(SessionEvent.SPEECH_DONE); afterReply() },
    )

    fun voices() = voice.voices()

    private fun event(e: SessionEvent) {
        state = assistant.session.on(e)
    }

    fun update(change: (Data) -> Data) {
        data = change(data)
        runCatching { store.save(data) }.onFailure { notice = "Save avvaledu." }
    }

    fun send(input: String, source: Source = Source.TEXT) {
        if (input.isBlank()) return
        if (source == Source.TEXT) stop()
        notice = null
        deliver(assistant.handle(UserInput(input, source, System.currentTimeMillis())), input)
    }

    private fun deliver(turn: AssistantTurn, userText: String?) {
        pending = assistant.pending
        state = turn.state
        val added = listOfNotNull(userText?.let { Message(true, it) }, Message(false, turn.replyText))
        update { it.copy(messages = (it.messages + added).takeLast(200)) }
        if (data.settings.speakReplies && voice.speak(turn.speechText, turn.replyText, data.settings)) {
            event(SessionEvent.REPLY_SPOKEN)
        } else {
            afterReply()
        }
    }

    private fun afterReply() {
        when {
            // Waiting for a confirmation tap ends the hands-free session.
            pending != null -> {
                handsFree = false
                event(SessionEvent.NEEDS_CONFIRMATION)
            }
            handsFree && data.settings.continuous -> voice.listen(data.settings.systemRecognizer)
            else -> handsFree = false
        }
    }

    /** Also used to interrupt speech: it stops playback and listens at once. */
    fun listen() {
        notice = null
        handsFree = true
        event(SessionEvent.MIC_START)
        voice.listen(data.settings.systemRecognizer)
    }

    fun stop() {
        handsFree = false
        voice.stop()
        event(SessionEvent.STOP)
    }

    fun confirm() {
        val proposal = pending ?: return
        stop()
        pending = null
        val action = assistant.confirm(proposal.id) ?: return
        deliver(assistant.report(execute(getApplication(), action)), null)
    }

    fun cancel() {
        pending = null
        voice.stop()
        assistant.cancel()
        state = assistant.session.state
    }

    fun deleteEverything() {
        cancel()
        store.wipe()
        notice = null
        data = Data()
    }

    override fun onCleared() = voice.release()
}
