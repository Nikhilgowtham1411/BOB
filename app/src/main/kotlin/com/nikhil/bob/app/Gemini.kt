package com.nikhil.bob.app

import com.nikhil.bob.core.Destinations
import com.nikhil.bob.core.Line
import com.nikhil.bob.core.ModelCommand
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class ModelReply(val line: Line, val command: ModelCommand?)

/**
 * Optional cloud conversation, used only after the owner turns it on and adds a key.
 * Sends recent non-private chat lines. Blocking; call off the main thread.
 */
object Gemini {
    private val prompt = """
        You are BOB, a personal assistant on the owner's Android phone. Talk like a friendly person in natural
        Telugu written in Latin letters (Tanglish). Use English only if the owner writes fully in English.
        Keep replies short, usually one to three sentences. Never claim you did something on the phone.
        Answer only with JSON: {"reply": "...", "speech": "the reply in Telugu script", "action": null}
        Set "action" only when the latest message clearly asks for one of these:
        {"type":"open_app","app":"..."}
        {"type":"navigate","app":"...","destination":"..."} allowed: ${Destinations.byApp}
        {"type":"open_chat","chat":"name of a WhatsApp chat","message":"draft text, optional"}
        {"type":"timer","seconds":"300"}  {"type":"alarm","hour":"6","minute":"30"}
        {"type":"call","number":"digits"}  {"type":"sms","number":"digits","body":"..."}
        {"type":"back"}  {"type":"scroll","direction":"down"}
        Never invent a phone number. If something needed is missing, ask for it and leave action null.
        If the owner asks for something outside this list, say plainly that you cannot do it yet.
    """.trimIndent()

    fun ask(key: String, model: String, history: List<Message>): ModelReply {
        // The API expects alternating turns that start with the user.
        val turns = mutableListOf<Pair<String, String>>()
        history.filterNot { it.private }.takeLast(8).forEach { m ->
            val role = if (m.fromUser) "user" else "model"
            if (turns.lastOrNull()?.first == role) {
                turns[turns.lastIndex] = role to turns.last().second + "\n" + m.text
            } else if (turns.isNotEmpty() || m.fromUser) {
                turns.add(role to m.text)
            }
        }
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", parts(prompt)))
            .put("contents", JSONArray(turns.map { JSONObject().put("role", it.first).put("parts", parts(it.second)) }))
            .put("generationConfig", JSONObject().put("responseMimeType", "application/json"))

        val safeModel = model.trim().filter { it.isLetterOrDigit() || it in "-._" }
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$safeModel:generateContent")
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("x-goog-api-key", key.trim())
            connection.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = connection.responseCode
            if (code != 200) {
                throw IOException(
                    when (code) {
                        400, 401, 403 -> "AI key pani cheyyatledu (error $code). Settings lo key check chey."
                        404 -> "AI model \"$safeModel\" dorakaledu. Settings lo model peru marchu."
                        429 -> "AI free limit ayipoyindi. Konchem sepu aagu."
                        else -> "AI service error $code."
                    },
                )
            }
            return parse(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    private fun parts(text: String) = JSONArray().put(JSONObject().put("text", text))

    private fun parse(response: String): ModelReply {
        val list = JSONObject(response).getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts")
        val text = (0 until list.length()).map { list.getJSONObject(it) }
            .filterNot { it.optBoolean("thought") }.joinToString("") { it.optString("text") }
        val json = JSONObject(text.substring(text.indexOf('{'), text.lastIndexOf('}') + 1))
        val reply = json.getString("reply")
        val command = json.optJSONObject("action")?.let { a ->
            val args = mutableMapOf<String, String>()
            a.keys().forEach { k -> if (k != "type" && !a.isNull(k)) args[k] = a.get(k).toString() }
            ModelCommand(a.optString("type"), args)
        }
        return ModelReply(Line(reply, json.optString("speech", reply)), command)
    }
}
