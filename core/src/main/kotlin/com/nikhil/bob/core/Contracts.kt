package com.nikhil.bob.core

enum class Source { TEXT, VOICE }

data class UserInput(val text: String, val source: Source = Source.TEXT, val timestamp: Long = 0, val sessionId: String = "local")

enum class IntentType {
    GREETING, SMALL_TALK, HELP, TIME,
    OPEN_APP, CALL, MESSAGE, TIMER, ALARM, DRAFT_REPLY,
    SET_STATUS, SAVE_MEMORY, SHOW_MEMORY, FORGET_MEMORY,
    CANCEL, ADVICE, UNSUPPORTED, UNKNOWN,
}

data class IntentResult(
    val intent: IntentType,
    val confidence: Float,
    val slots: Map<String, String> = emptyMap(),
    val missingFields: List<String> = emptyList(),
) {
    val requiresClarification get() = missingFields.isNotEmpty()
}

enum class Status(val label: String, val template: String) {
    FREE("Free", ""),
    SLEEP("Nidra", "Nidrapotunnadu. Lechinappudu reply isthadu."),
    CHARGING("Charging", "Phone charging lo undi. Konchem sepu tarvatha matladandi."),
    BUSY("Busy", "Ippudu busy ga unnadu. Tarvatha reply isthadu."),
    WORK("Work", "Work lo unnadu. Later contact avvandi."),
}

sealed interface Action {
    data class OpenApp(val name: String) : Action
    data class Dial(val number: String) : Action
    data class Sms(val number: String, val body: String) : Action
    data class Timer(val seconds: Int) : Action
    data class Alarm(val hour: Int, val minute: Int) : Action
    data class Share(val text: String) : Action
}

enum class RiskLevel { LOW, REVERSIBLE, EXTERNAL }

data class ActionProposal(
    val id: Long,
    val action: Action,
    val summary: String,
    val riskLevel: RiskLevel,
    val requiredPermissions: List<String>,
    val requiresConfirmation: Boolean,
)

enum class ActionStatus { HANDED_OFF, FAILED, DENIED }

/** HANDED_OFF means Android accepted the intent, not that the user finished the task there. */
data class ActionResult(val status: ActionStatus, val summary: String, val errorCode: String? = null, val timestamp: Long = 0)

enum class MemoryCategory { FACT, PREFERENCE }

data class MemoryItem(
    val id: Long,
    val value: String,
    val category: MemoryCategory = MemoryCategory.FACT,
    val source: Source = Source.TEXT,
    val createdAt: Long = 0,
    val userApproved: Boolean = true,
    val expiresAt: Long? = null,
)

/** [replyText] is shown in Tanglish; [speechText] is Telugu script for the TTS voice. */
data class AssistantTurn(
    val replyText: String,
    val speechText: String,
    val state: SessionState,
    val proposal: ActionProposal? = null,
)
