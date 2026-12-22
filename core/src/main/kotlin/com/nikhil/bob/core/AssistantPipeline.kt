package com.nikhil.bob.core

import java.util.Locale

/** Conservative cleanup only: this must not translate or reinterpret user intent. */
class TanglishNormalizer {
    fun normalize(text: String): String = text
        .replace('’', '\'')
        .trim()
        .lowercase(Locale.ROOT)
        .replace(Regex("\\s+"), " ")
}

/** Rule-based first milestone. A model adapter can replace this behind the same contract. */
class IntentRouter {
    fun route(normalizedText: String): IntentResult {
        val text = normalizedText.trim()
        if (text.isEmpty()) return IntentResult(IntentType.UNKNOWN, 0.0)

        if (containsAny(text, "cancel", "vaddu", "aapu", "stop")) {
            return IntentResult(IntentType.CANCEL_PENDING_ACTION, 0.98)
        }
        if (containsAny(text, "busy", "work lo unna", "work lo busy")) {
            return IntentResult(IntentType.SET_BUSY_STATUS, 0.82)
        }
        if (containsAny(text, "reply ivvu", "reply prepare", "draft prepare", "message draft")) {
            val intent = if (containsAny(text, "send chey", "send it", "pampinchu")) {
                IntentType.SEND_MESSAGE
            } else IntentType.PREPARE_REPLY
            return IntentResult(intent, 0.86)
        }
        return IntentResult(IntentType.CONVERSATION, 0.55)
    }

    private fun containsAny(text: String, vararg phrases: String): Boolean =
        phrases.any { phrase -> text.contains(phrase) }
}

/**
 * Core orchestrator has no Android dependencies and never performs external actions.
 * It returns proposals for the app layer to display and confirm.
 */
class AssistantOrchestrator(
    private val normalizer: TanglishNormalizer = TanglishNormalizer(),
    private val router: IntentRouter = IntentRouter(),
) {
    fun handle(input: UserInput): AssistantTurn {
        val normalized = normalizer.normalize(input.text)
        val intent = router.route(normalized)
        return when (intent.type) {
            IntentType.CANCEL_PENDING_ACTION -> AssistantTurn(
                normalized, intent, "Sare, pending action ni cancel chesthanu."
            )
            IntentType.SET_BUSY_STATUS -> {
                val proposal = ActionProposal(
                    type = ActionType.SET_STATUS,
                    parameters = mapOf("status" to "busy"),
                    summary = "Busy status set cheyyali",
                    risk = RiskLevel.REVERSIBLE,
                    status = ProposalStatus.AWAITING_CONFIRMATION,
                    requiresConfirmation = true,
                )
                AssistantTurn(normalized, intent, "Busy status set cheyyala?", proposal)
            }
            IntentType.PREPARE_REPLY, IntentType.SEND_MESSAGE -> {
                val proposal = ActionProposal(
                    type = ActionType.OPEN_MESSAGE_COMPOSER,
                    parameters = mapOf("instruction" to input.text),
                    summary = "Mee instruction base chesi reply draft prepare cheyyali",
                    risk = RiskLevel.EXTERNAL_EFFECT,
                    status = ProposalStatus.AWAITING_CONFIRMATION,
                    requiresConfirmation = true,
                )
                AssistantTurn(
                    normalized, intent,
                    "Reply draft prepare chestha. Recipient and final message confirm ayyaka maatrame send cheyyali.",
                    proposal,
                )
            }
            IntentType.CONVERSATION -> AssistantTurn(
                normalized, intent, "Cheppu, nenu help chestha."
            )
            IntentType.UNKNOWN -> AssistantTurn(
                normalized, intent, "Ardham kaaledu. Inkosari chepthava?"
            )
        }
    }
}

enum class SessionState {
    IDLE, LISTENING, TRANSCRIBING, THINKING, SPEAKING,
    AWAITING_CONFIRMATION, EXECUTING, INTERRUPTED, ERROR,
}

/** Small explicit state machine; UI/voice adapters own actual microphone and playback. */
class SessionStateMachine(initial: SessionState = SessionState.IDLE) {
    var state: SessionState = initial
        private set

    fun transitionTo(next: SessionState): Boolean {
        if (next !in allowed[state].orEmpty()) return false
        state = next
        return true
    }

    companion object {
        private val allowed = mapOf(
            SessionState.IDLE to setOf(SessionState.LISTENING, SessionState.THINKING),
            SessionState.LISTENING to setOf(SessionState.TRANSCRIBING, SessionState.INTERRUPTED, SessionState.IDLE, SessionState.ERROR),
            SessionState.TRANSCRIBING to setOf(SessionState.THINKING, SessionState.LISTENING, SessionState.ERROR),
            SessionState.THINKING to setOf(SessionState.SPEAKING, SessionState.AWAITING_CONFIRMATION, SessionState.IDLE, SessionState.ERROR),
            SessionState.SPEAKING to setOf(SessionState.INTERRUPTED, SessionState.LISTENING, SessionState.IDLE, SessionState.ERROR),
            SessionState.AWAITING_CONFIRMATION to setOf(SessionState.EXECUTING, SessionState.THINKING, SessionState.IDLE, SessionState.ERROR),
            SessionState.EXECUTING to setOf(SessionState.SPEAKING, SessionState.IDLE, SessionState.ERROR),
            SessionState.INTERRUPTED to setOf(SessionState.LISTENING, SessionState.THINKING, SessionState.IDLE),
            SessionState.ERROR to setOf(SessionState.IDLE, SessionState.LISTENING),
        )
    }
}
