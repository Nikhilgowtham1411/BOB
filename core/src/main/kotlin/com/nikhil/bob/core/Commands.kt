package com.nikhil.bob.core

/** In-app sections BOB knows how to look for. */
object Destinations {
    val byApp = mapOf(
        "instagram" to setOf("home", "search", "reels", "profile", "messages"),
        "youtube" to setOf("home", "shorts", "subscriptions"),
        "whatsapp" to setOf("chats", "updates", "calls"),
    )

    internal val words = mapOf(
        "reels" to "reels", "reel" to "reels", "shorts" to "shorts", "subscriptions" to "subscriptions",
        "home" to "home", "search" to "search", "profile" to "profile", "messages" to "messages", "dm" to "messages", "dms" to "messages",
        "inbox" to "messages", "chats" to "chats", "status" to "updates", "updates" to "updates", "calls" to "calls",
    )

    internal val defaultApp = mapOf(
        "reels" to "instagram", "shorts" to "youtube", "subscriptions" to "youtube",
        "chats" to "whatsapp", "updates" to "whatsapp", "calls" to "whatsapp",
    )
}

/** An action suggested by a language model. It is untrusted: validated here and always confirmed. */
data class ModelCommand(val type: String, val args: Map<String, String>) {
    fun toAction(): Action? {
        fun text(key: String, max: Int = 80) = args[key]?.trim()?.takeIf { it.isNotEmpty() && it.length <= max }
        fun number() = text("number", 20)?.filter { it != ' ' && it != '-' }
            ?.takeIf { Regex("\\+?\\d{6,15}").matches(it) }
        return when (type) {
            "open_app" -> text("app")?.let(Action::OpenApp)
            "navigate" -> {
                val app = text("app")?.lowercase() ?: return null
                val destination = text("destination")?.lowercase() ?: return null
                Action.Navigate(app, destination).takeIf { Destinations.byApp[app]?.contains(destination) == true }
            }
            "open_chat" -> text("chat")?.let { Action.OpenChat(it, text("message", 500)) }
            "timer" -> args["seconds"]?.toIntOrNull()?.takeIf { it in 1..86_400 }?.let(Action::Timer)
            "alarm" -> {
                val hour = args["hour"]?.toIntOrNull()?.takeIf { it in 0..23 } ?: return null
                val minute = (args["minute"] ?: "0").toIntOrNull()?.takeIf { it in 0..59 } ?: return null
                Action.Alarm(hour, minute)
            }
            "call" -> number()?.let { Action.Call(it, it) }
            "sms" -> {
                val to = number() ?: return null
                Action.Send(to, to, text("body", 500) ?: return null, Channel.SMS)
            }
            "back" -> Action.Back
            "scroll" -> Action.Scroll(args["direction"] != "up")
            else -> null
        }
    }
}
