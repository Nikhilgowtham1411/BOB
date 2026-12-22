package com.nikhil.bob.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AssistantPipelineTest {
    private val orchestrator = AssistantOrchestrator()

    private fun input(text: String) = UserInput(
        text = text,
        sessionId = "test-session",
        timestampEpochMillis = 1L,
    )

    @Test fun normalizerTrimsAndCollapsesWhitespace() {
        assertEquals("busy ga unna", TanglishNormalizer().normalize("  BUSY   GA unna  "))
    }

    @Test fun cancelTakesPriorityOverReplyIntent() {
        val turn = orchestrator.handle(input("reply ivvu vaddu cancel"))
        assertEquals(IntentType.CANCEL_PENDING_ACTION, turn.intent.type)
        assertNull(turn.proposedAction)
    }

    @Test fun replyRequestCreatesDraftProposalNotSilentSend() {
        val turn = orchestrator.handle(input("busy ani reply ivvu"))
        assertEquals(IntentType.PREPARE_REPLY, turn.intent.type)
        assertNotNull(turn.proposedAction)
        assertEquals(ActionType.OPEN_MESSAGE_COMPOSER, turn.proposedAction?.type)
        assertTrue(turn.proposedAction!!.requiresConfirmation)
    }

    @Test fun busyStatusRequiresConfirmation() {
        val turn = orchestrator.handle(input("nenu work lo busy ga unna"))
        assertEquals(IntentType.SET_BUSY_STATUS, turn.intent.type)
        assertTrue(turn.proposedAction?.requiresConfirmation == true)
    }

    @Test fun sessionMachineRejectsInvalidTransition() {
        val machine = SessionStateMachine()
        assertFalse(machine.transitionTo(SessionState.SPEAKING))
        assertTrue(machine.transitionTo(SessionState.LISTENING))
        assertTrue(machine.transitionTo(SessionState.TRANSCRIBING))
        assertTrue(machine.transitionTo(SessionState.THINKING))
    }
}
