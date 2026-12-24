package com.nikhil.bob.core

/** What the on-device model answered: either words for the owner, or a command for BOB to run. */
data class ModelText(val reply: String, val command: String?) {
    companion object {
        fun parse(raw: String): ModelText {
            val text = raw.replace(Regex("(?s)<think>.*?</think>"), "").trim()
            val command = Regex("(?im)^\\W*COMMAND\\s*:\\s*(.+)$").find(text)?.groupValues?.get(1)
                ?.trim(' ', '"', '*', '`', '.')?.takeIf { it.isNotEmpty() && it.length <= 300 }
            return ModelText(if (command == null) text.take(1500) else "", command)
        }
    }
}
