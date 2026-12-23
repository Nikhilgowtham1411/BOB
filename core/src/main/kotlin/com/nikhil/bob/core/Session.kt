package com.nikhil.bob.core

enum class SessionState {
    IDLE, LISTENING, TRANSCRIBING, THINKING, SPEAKING, INTERRUPTED, EXECUTING, AWAITING_CONFIRMATION, ERROR
}

enum class SessionEvent {
    MIC_START, SPEECH_ENDED, INPUT, REPLY_SPOKEN, SPEECH_DONE, NEEDS_CONFIRMATION, INTERRUPT, CONFIRMED,
    EXECUTED, FAILED, STOP
}

/** Explicit transition table. Events that do not apply leave the state unchanged. */
class SessionController {
    var state = SessionState.IDLE
        private set

    fun on(event: SessionEvent): SessionState {
        state = when (event) {
            SessionEvent.STOP -> SessionState.IDLE
            SessionEvent.FAILED -> SessionState.ERROR
            SessionEvent.INPUT -> SessionState.THINKING
            SessionEvent.MIC_START ->
                if (state == SessionState.SPEAKING) SessionState.INTERRUPTED else SessionState.LISTENING
            SessionEvent.INTERRUPT -> if (state == SessionState.SPEAKING) SessionState.INTERRUPTED else state
            SessionEvent.SPEECH_ENDED -> if (state == SessionState.LISTENING) SessionState.TRANSCRIBING else state
            SessionEvent.REPLY_SPOKEN -> SessionState.SPEAKING
            SessionEvent.SPEECH_DONE -> if (state == SessionState.SPEAKING) SessionState.IDLE else state
            SessionEvent.NEEDS_CONFIRMATION -> SessionState.AWAITING_CONFIRMATION
            SessionEvent.CONFIRMED -> if (state == SessionState.AWAITING_CONFIRMATION) SessionState.EXECUTING else state
            SessionEvent.EXECUTED -> if (state == SessionState.EXECUTING) SessionState.IDLE else state
        }
        // An interrupted reply goes straight on to listening.
        if (state == SessionState.INTERRUPTED && event == SessionEvent.MIC_START) state = SessionState.LISTENING
        return state
    }
}
