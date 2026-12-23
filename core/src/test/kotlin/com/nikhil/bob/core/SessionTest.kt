package com.nikhil.bob.core

import kotlin.test.assertEquals
import kotlin.test.Test

class SessionTest {
    @Test fun bargeInAndStop() {
        val s = SessionController()
        s.on(SessionEvent.INPUT)
        s.on(SessionEvent.REPLY_SPOKEN)
        assertEquals(SessionState.INTERRUPTED, s.on(SessionEvent.INTERRUPT))
        assertEquals(SessionState.LISTENING, s.on(SessionEvent.MIC_START))
        assertEquals(SessionState.TRANSCRIBING, s.on(SessionEvent.SPEECH_ENDED))
        assertEquals(SessionState.IDLE, s.on(SessionEvent.STOP))
        assertEquals(SessionState.IDLE, s.on(SessionEvent.CONFIRMED))
    }
}
