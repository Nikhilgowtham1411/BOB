package com.nikhil.bob.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import com.nikhil.bob.core.MemoryCategory
import com.nikhil.bob.core.MemoryItem
import com.nikhil.bob.core.Source
import com.nikhil.bob.core.Status
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** [private] messages are never sent to the AI model. */
data class Message(val fromUser: Boolean, val text: String, val private: Boolean = false)

data class Settings(
    val speakReplies: Boolean = true,
    val continuous: Boolean = false,
    val systemRecognizer: Boolean = false,
    val voice: String = "",
    val rate: Float = 1f,
    val pitch: Float = 1f,
    val aiEnabled: Boolean = false,
    val apiKey: String = "",
    val model: String = DEFAULT_MODEL,
) {
    companion object {
        const val DEFAULT_MODEL = "gemini-3.8-flash"
    }
}

data class Data(
    val messages: List<Message> = emptyList(),
    val memories: List<MemoryItem> = emptyList(),
    val memoryPaused: Boolean = false,
    val status: Status = Status.FREE,
    val settings: Settings = Settings(),
) {
    /** The API key is left out of exports. */
    fun toJson(includeSecrets: Boolean = true): JSONObject = JSONObject()
        .put("messages", JSONArray(messages.map { JSONObject().put("u", it.fromUser).put("t", it.text).put("p", it.private) }))
        .put(
            "memories",
            JSONArray(
                memories.map {
                    JSONObject().put("id", it.id).put("value", it.value).put("category", it.category.name)
                        .put("source", it.source.name).put("createdAt", it.createdAt).put("approved", it.userApproved)
                        .put("expiresAt", it.expiresAt)
                },
            ),
        )
        .put("memoryPaused", memoryPaused)
        .put("status", status.name)
        .put(
            "settings",
            JSONObject().put("speak", settings.speakReplies).put("continuous", settings.continuous)
                .put("systemRecognizer", settings.systemRecognizer)
                .put("voice", settings.voice).put("rate", settings.rate.toDouble()).put("pitch", settings.pitch.toDouble())
                .put("ai", settings.aiEnabled).put("model", settings.model)
                .put("apiKey", if (includeSecrets) settings.apiKey else ""),
        )

    companion object {
        fun fromJson(o: JSONObject): Data {
            val m = o.getJSONArray("messages")
            val f = o.getJSONArray("memories")
            val s = o.getJSONObject("settings")
            return Data(
                List(m.length()) { m.getJSONObject(it).let { x -> Message(x.getBoolean("u"), x.getString("t"), x.optBoolean("p")) } },
                List(f.length()) {
                    val x = f.getJSONObject(it)
                    MemoryItem(
                        x.getLong("id"), x.getString("value"), MemoryCategory.valueOf(x.getString("category")),
                        Source.valueOf(x.getString("source")), x.getLong("createdAt"), x.getBoolean("approved"),
                        if (x.has("expiresAt")) x.getLong("expiresAt") else null,
                    )
                },
                o.getBoolean("memoryPaused"),
                Status.valueOf(o.getString("status")),
                Settings(
                    s.getBoolean("speak"), s.getBoolean("continuous"), s.getBoolean("systemRecognizer"),
                    s.getString("voice"),
                    s.getDouble("rate").toFloat(), s.getDouble("pitch").toFloat(),
                    s.optBoolean("ai"), s.optString("apiKey"), s.optString("model", Settings.DEFAULT_MODEL),
                ),
            )
        }
    }
}

/** One AES-GCM encrypted file; the key never leaves Android Keystore. */
class Store(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "data.bin"))

    /** True when an existing file could not be read. It is then left untouched until the user deletes it. */
    var unreadable = false
        private set

    fun load(): Data {
        if (!file.baseFile.exists()) return Data()
        return runCatching {
            val bytes = file.readFully()
            val cipher = Cipher.getInstance(TRANSFORM)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, 12))
            Data.fromJson(JSONObject(String(cipher.doFinal(bytes, 12, bytes.size - 12), Charsets.UTF_8)))
        }.getOrElse { unreadable = true; Data() }
    }

    fun save(data: Data) {
        if (unreadable) return
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val out = cipher.iv + cipher.doFinal(data.toJson().toString().toByteArray(Charsets.UTF_8))
        val stream = file.startWrite()
        try {
            stream.write(out)
            file.finishWrite(stream)
        } catch (e: Exception) {
            file.failWrite(stream)
            throw e
        }
    }

    fun wipe() {
        file.delete()
        unreadable = false
    }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as SecretKey?)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build(),
            )
            generateKey()
        }
    }

    private companion object {
        const val ALIAS = "bob-data"
        const val TRANSFORM = "AES/GCM/NoPadding"
    }
}
