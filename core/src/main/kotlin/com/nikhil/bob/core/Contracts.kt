package com.nikhil.bob.core

enum class Source { TEXT, VOICE }

data class UserInput(val text: String, val source: Source = Source.TEXT, val timestamp: Long = 0, val sessionId: String = "local")

enum class IntentType {
    GREETING, SMALL_TALK, HELP, TIME,
    OPEN_APP, CALL, MESSAGE, TIMER, ALARM, DRAFT_REPLY,
    SET_STATUS, SAVE_MEMORY, SHOW_MEMORY, FORGET_MEMORY,
    NAVIGATE, CHAT, BACK, SCROLL, DEVICE,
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
    data class Call(val name: String, val number: String) : Action
    /** Actually sends. [name] is the contact's saved name, or the number when there is none. */
    data class Send(val name: String, val number: String, val body: String, val channel: Channel) : Action
    data class Torch(val on: Boolean) : Action
    /** Android does not let apps switch Bluetooth or Wi-Fi, so these open the settings screen. */
    data class SystemPanel(val bluetooth: Boolean) : Action
    data object Downloads : Action
    data class Play(val query: String, val app: String?) : Action
    data class Timer(val seconds: Int) : Action
    data class Alarm(val hour: Int, val minute: Int) : Action
    data class Share(val text: String) : Action
    /** A named section inside an app, from [Destinations]. */
    data class Navigate(val app: String, val destination: String) : Action
    /** Opens a WhatsApp chat and optionally types a draft. It never sends; see [Send]. */
    data class OpenChat(val chat: String, val message: String?) : Action
    data object Back : Action
    data class Scroll(val forward: Boolean) : Action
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

enum class ActionStatus { DONE, HANDED_OFF, FAILED, DENIED }

/** DONE means the result was checked on screen. HANDED_OFF means Android accepted the intent, not that the user finished the task there. */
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
    /** Identifies the user turn, so a late model answer can be dropped. */
    val turnId: Long = 0,
    /** The rules could only answer weakly; a model may do better. */
    val needsModel: Boolean = false,
    /** Holds memory, numbers or message text: never send it to a model. */
    val private: Boolean = false,
    /** Answers the owner can tap instead of typing. */
    val choices: List<String> = emptyList(),
    /** "contacts" when this request can run once that permission is granted. */
    val permission: String? = null,
)
