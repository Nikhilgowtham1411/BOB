package com.nikhil.bob.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nikhil.bob.core.Action
import com.nikhil.bob.core.ActionProposal
import com.nikhil.bob.core.ActionResult
import com.nikhil.bob.core.ActionStatus
import com.nikhil.bob.core.AssistantOrchestrator
import com.nikhil.bob.core.AssistantTurn
import com.nikhil.bob.core.InMemoryRepository
import com.nikhil.bob.core.Line
import com.nikhil.bob.core.MemoryRepository
import com.nikhil.bob.core.SessionEvent
import com.nikhil.bob.core.SessionState
import com.nikhil.bob.core.Source
import com.nikhil.bob.core.UserInput
import kotlin.concurrent.thread

/**
 * The single assistant shared by the app screen and the floating bubble, so both show one conversation.
 * Main thread only.
 */
class Brain private constructor(private val context: Context) {
    private val store = Store(context)
    private val main = Handler(Looper.getMainLooper())

    var data by mutableStateOf(store.load())
        private set
    var state by mutableStateOf(SessionState.IDLE)
        private set
    var pending by mutableStateOf<ActionProposal?>(null)
        private set
    var notice by mutableStateOf(if (store.unreadable) "Saved data chadavaleka poyanu. Settings lo delete chesthe fresh start." else null)
        private set

    /** The floating panel is built from plain views, so it listens here. */
    var onChange: (() -> Unit)? = null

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
            this@Brain.update { it.copy(memories = repo.items()) }
        }
    }

    private val assistant = AssistantOrchestrator(
        memory, { data.status }, { s -> update { it.copy(status = s) } },
        contacts = { readContacts(context) }, defaultChannel = { data.settings.channel },
    )

    /** Names to offer as buttons when the assistant asks "which one?". */
    var choices by mutableStateOf<List<String>>(emptyList())
        private set

    /** A permission the screen should ask for now; [afterPermission] resumes the request. */
    var permissionRequest by mutableStateOf<String?>(null)
        private set
    private var afterPermission: ((Boolean) -> Unit)? = null

    private fun need(permission: String, resume: (Boolean) -> Unit) {
        afterPermission = resume
        permissionRequest = permission
        // Only an activity can show the system dialog.
        if (!appVisible) {
            BobOverlayService.instance?.closePanel()
            context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    var appVisible = false

    fun permissionAnswered(granted: Boolean) {
        val resume = afterPermission
        afterPermission = null
        permissionRequest = null
        resume?.invoke(granted)
    }
    private var handsFree = false
    private val voice = Voice(
        context,
        onListening = { event(SessionEvent.MIC_START) },
        onProcessing = { event(SessionEvent.SPEECH_ENDED) },
        onResult = { send(it, Source.VOICE) },
        onError = { notice = it; handsFree = false; event(SessionEvent.FAILED) },
        onSpoken = { event(SessionEvent.SPEECH_DONE); afterReply() },
    )

    private val model = LocalModel(context)
    var modelReady by mutableStateOf(model.installed)
        private set
    var modelNote by mutableStateOf<String?>(null)
        private set
    var thinking by mutableStateOf(false)
        private set

    fun importModel(uri: Uri) {
        modelNote = "Model copy avuthundi..."
        thread {
            var shown = 0L
            val result = runCatching {
                model.import(uri) { bytes ->
                    if (bytes - shown > 100_000_000) {
                        shown = bytes
                        main.post { modelNote = "Model copy: ${bytes / 1_000_000} MB" }
                    }
                }
            }
            main.post {
                modelReady = model.installed
                modelNote = result.exceptionOrNull()?.let { "Model add avvaledu: ${it.message}" } ?: "Model ready."
                changed()
            }
        }
    }

    fun deleteModel() {
        thread {
            model.delete()
            main.post {
                modelReady = false
                modelNote = null
            }
        }
    }

    /** The rules could not understand this turn, so the model reads it. Its commands go through the same rules. */
    private fun askModel(input: String, turn: AssistantTurn) {
        val history = data.messages.dropLast(1)
        val facts = if (data.memoryPaused) emptyList() else data.memories.map { it.value }
        thinking = true
        state = turn.state
        changed()
        thread {
            val result = runCatching { model.answer(input, facts, history) }
            main.post {
                thinking = false
                val answer = result.getOrNull()
                val command = answer?.command
                val next = when {
                    command != null -> assistant.acceptCommand(turn.turnId, command)
                    answer != null && answer.reply.isNotBlank() -> assistant.acceptModel(turn.turnId, Line(answer.reply, answer.reply), null)
                    else -> null
                }
                // acceptCommand moves to a new turn; a newer owner message must still win.
                if (next == null && turn.turnId != latest) return@post changed()
                result.exceptionOrNull()?.let { notice = "Model run avvaledu: ${it.message?.take(120)}" }
                val shown = next ?: turn
                choices = shown.choices
                deliver(shown)
                if (shown.permission == "contacts") {
                    need(Manifest.permission.READ_CONTACTS) { ok -> if (ok && command != null) rerun(command) }
                }
            }
        }
    }

    /** The newest turn the owner started. */
    private var latest = 0L

    private fun rerun(command: String) {
        val turn = assistant.handle(UserInput(command), suggested = true)
        latest = turn.turnId
        choices = turn.choices
        deliver(turn)
    }

    fun voices() = voice.voices()

    private fun changed() {
        onChange?.invoke()
    }

    private fun event(e: SessionEvent) {
        state = assistant.session.on(e)
        changed()
    }

    fun update(change: (Data) -> Data) {
        data = change(data)
        runCatching { store.save(data) }.onFailure { notice = "Save avvaledu." }
        changed()
    }

    fun send(input: String, source: Source = Source.TEXT, repeat: Boolean = false) {
        if (input.isBlank()) return
        if (source == Source.TEXT) stop()
        notice = null
        val turn = assistant.handle(UserInput(input, source, System.currentTimeMillis()))
        latest = turn.turnId
        thinking = false
        if (!repeat) add(Message(true, input, turn.private))
        choices = turn.choices
        if (turn.needsModel && modelReady) askModel(input, turn) else deliver(turn)
        // Ask once; on approval the same request runs again by itself.
        if (turn.permission == "contacts" && !repeat) {
            need(Manifest.permission.READ_CONTACTS) { ok ->
                if (ok) send(input, source, repeat = true) else notice = "Contacts permission lekunda peru tho vethakalenu. Number cheppu."
            }
        }
    }

    private fun add(message: Message) = update { it.copy(messages = (it.messages + message).takeLast(200)) }

    private fun deliver(turn: AssistantTurn) {
        pending = assistant.pending
        state = turn.state
        val proposal = turn.proposal
        if (proposal != null && !proposal.requiresConfirmation) {
            run(proposal)
            return
        }
        add(Message(false, turn.replyText, turn.private))
        speak(turn)
    }

    private fun speak(turn: AssistantTurn) {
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
            handsFree && data.settings.continuous -> voice.listen()
            else -> {
                handsFree = false
                // Without speech nothing else would end the turn.
                if (state == SessionState.THINKING) event(SessionEvent.STOP)
            }
        }
    }

    /** Also used to interrupt speech: it stops playback and listens at once. */
    fun listen() {
        notice = null
        handsFree = true
        event(SessionEvent.MIC_START)
        voice.listen()
    }

    fun stopListening() {
        handsFree = false
        voice.stopListening()
        if (state == SessionState.LISTENING || state == SessionState.TRANSCRIBING) event(SessionEvent.STOP)
    }

    fun stop() {
        handsFree = false
        voice.stop()
        event(SessionEvent.STOP)
    }

    fun confirm() {
        pending?.let(::run)
    }

    private fun run(proposal: ActionProposal) {
        handsFree = false
        voice.stop()
        pending = null
        val action = assistant.confirm(proposal.id) ?: return
        state = assistant.session.state
        changed()
        perform(action)
    }

    private fun perform(action: Action) {
        execute(context, action) { result ->
            val missing = result.errorCode?.takeIf { it.startsWith(NEEDS) }?.removePrefix(NEEDS)
            if (missing == null) {
                finished(result)
            } else {
                need(missing) { ok -> if (ok) perform(action) else finished(result) }
            }
        }
    }

    private fun finished(result: ActionResult) {
        val turn = assistant.report(result)
        state = turn.state
        add(Message(false, turn.replyText, private = true))
        // The user is usually looking at the other app by now.
        if (BobOverlayService.instance?.panelOpen != true) Toast.makeText(context, result.summary, Toast.LENGTH_LONG).show()
        if (result.status != ActionStatus.HANDED_OFF && data.settings.speakReplies) speak(turn)
    }

    fun cancel() {
        choices = emptyList()
        thinking = false
        latest = -1
        pending = null
        voice.stop()
        assistant.cancel()
        state = assistant.session.state
        changed()
    }

    fun deleteEverything() {
        cancel()
        store.wipe()
        notice = null
        data = Data()
        changed()
    }

    companion object {
        private var instance: Brain? = null
        fun get(context: Context) = instance ?: Brain(context.applicationContext).also { instance = it }
    }
}
