package com.nikhil.bob.core

/** Source of a user turn. Raw audio is deliberately not part of the core contract. */
enum class InputSource { TEXT, SPEECH_TRANSCRIPT }

data class UserInput(
    val text: String,
    val source: InputSource = InputSource.TEXT,
    val sessionId: String,
    val timestampEpochMillis: Long,
)

enum class IntentType {
    CONVERSATION,
    PREPARE_REPLY,
    SEND_MESSAGE,
    SET_BUSY_STATUS,
    CANCEL_PENDING_ACTION,
    UNKNOWN,
}

enum class RiskLevel { LOW, REVERSIBLE, EXTERNAL_EFFECT, RESTRICTED }

enum class ActionType { OPEN_MESSAGE_COMPOSER, SEND_MESSAGE, SET_STATUS }

enum class ProposalStatus { AWAITING_CONFIRMATION, BLOCKED }

data class IntentResult(
    val type: IntentType,
    val confidence: Double,
    val slots: Map<String, String> = emptyMap(),
    val missingFields: List<String> = emptyList(),
) {
    init { require(confidence in 0.0..1.0) }
}

data class ActionProposal(
    val type: ActionType,
    val parameters: Map<String, String>,
    val summary: String,
    val risk: RiskLevel,
    val status: ProposalStatus,
    val requiresConfirmation: Boolean,
)

data class AssistantTurn(
    val normalizedInput: String,
    val intent: IntentResult,
    val replyText: String,
    val proposedAction: ActionProposal? = null,
)

enum class ActionOutcomeStatus { COMPLETED, OPENED_DRAFT, CANCELLED, FAILED, UNSUPPORTED }

data class ActionOutcome(
    val status: ActionOutcomeStatus,
    val summary: String,
    val timestampEpochMillis: Long,
)
