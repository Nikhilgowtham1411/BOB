package com.nikhil.bob.app

import android.content.Context
import android.net.Uri
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import com.nikhil.bob.core.ModelText
import java.io.File

/**
 * The language model running on this phone. The owner downloads a .litertlm file and picks it once;
 * BOB copies it into private storage. Everything except [installed] and [name] blocks.
 */
class LocalModel(private val context: Context) {
    private val file = File(context.filesDir, "model.litertlm")
    private var engine: Engine? = null

    val installed get() = file.exists()

    @Synchronized
    fun import(uri: Uri, progress: (Long) -> Unit) {
        val part = File(context.filesDir, "model.part")
        try {
            context.contentResolver.openInputStream(uri)!!.use { input ->
                part.outputStream().use { output ->
                    val buffer = ByteArray(1 shl 20)
                    var copied = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        copied += n
                        progress(copied)
                    }
                    check(copied > 50_000_000) { "file chinnadi" }
                }
            }
            // Every model file starts with this marker, so a wrong download is caught here.
            val magic = ByteArray(8)
            part.inputStream().use { it.read(magic) }
            check(String(magic) == "LITERTLM") { ".litertlm model kaadu" }
            close()
            file.delete()
            check(part.renameTo(file)) { "save avvaledu" }
        } finally {
            part.delete()
        }
    }

    @Synchronized
    fun answer(owner: String, facts: List<String>, history: List<Message>): ModelText {
        val loaded = engine ?: Engine(
            EngineConfig(modelPath = file.path, backend = Backend.CPU(), cacheDir = context.cacheDir.path),
        ).also {
            it.initialize()
            engine = it
        }
        val config = ConversationConfig(
            systemInstruction = Contents.of(instructions(facts)),
            samplerConfig = SamplerConfig(topK = 40, topP = 0.95, temperature = 0.6),
        )
        val recent = history.takeLast(8).joinToString("\n") { (if (it.fromUser) "Owner: " else "BOB: ") + it.text.take(400) }
        val prompt = "Conversation so far:\n$recent\n\nAnswer the owner's last message: $owner"
        return loaded.createConversation(config).use { ModelText.parse(it.sendMessage(prompt).toString()) }
    }

    @Synchronized
    fun delete() {
        close()
        file.delete()
    }

    private fun close() {
        engine?.close()
        engine = null
    }

    private fun instructions(facts: List<String>) = """
        You are BOB, a personal assistant on the owner's Android phone. You run entirely on the phone.
        The owner writes Telugu in English letters mixed with English. Reply the same way, warmly, in 1 to 3 sentences.
        If the owner wants something done on the phone, answer with exactly one line starting with COMMAND:
        using one of these forms:
        COMMAND: send <message> to <name>
        COMMAND: send <message> to <name> on whatsapp
        COMMAND: call <name>
        COMMAND: <app name> open chey
        COMMAND: youtube play <what to play>
        COMMAND: <number> minutes timer
        COMMAND: alarm <h:mm am or pm>
        COMMAND: torch on
        COMMAND: torch off
        COMMAND: open downloads
        COMMAND: reels ki po
        COMMAND: next reel
        COMMAND: back po
        Never invent a name, number or message. If something is missing, ask for it instead.
        If it is not in the list, say honestly that you cannot do it yet. Never claim you did something.
    """.trimIndent() + if (facts.isEmpty()) "" else "\nThings the owner asked you to remember:\n" + facts.takeLast(20).joinToString("\n")
}
