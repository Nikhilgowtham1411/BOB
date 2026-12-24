package com.nikhil.bob.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings as SystemSettings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.nikhil.bob.core.SessionState
import com.nikhil.bob.core.Status

class MainActivity : ComponentActivity() {
    private val vm by lazy { Brain.get(this) }
    private val askMic = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent.getBooleanExtra(ASK_MIC, false)) askMic.launch(Manifest.permission.RECORD_AUDIO)
        setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    var settings by rememberSaveable { mutableStateOf(false) }
                    Box(Modifier.safeDrawingPadding().padding(12.dp)) {
                        if (settings) {
                            BackHandler { settings = false }
                            SettingsScreen(vm) { settings = false }
                        } else {
                            ChatScreen(vm) { vm.stop(); settings = true }
                        }
                    }
                }
            }
        }
    }

    // The microphone is never used while the app is off screen.
    override fun onStop() {
        super.onStop()
        vm.stopListening()
    }

    companion object {
        const val ASK_MIC = "ask_mic"
    }
}

@Composable
private fun ChatScreen(vm: Brain, openSettings: () -> Unit) {
    val context = LocalContext.current
    var input by rememberSaveable { mutableStateOf("") }
    var denied by remember { mutableStateOf(false) }
    val mic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        denied = !ok
        if (ok) vm.listen()
    }
    val list = rememberLazyListState()
    val messages = vm.data.messages
    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) list.animateScrollToItem(messages.lastIndex) }

    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                when (vm.state) {
                    SessionState.IDLE, SessionState.INTERRUPTED -> "Ready"
                    SessionState.LISTENING -> "Vintunna..."
                    SessionState.TRANSCRIBING, SessionState.THINKING -> "Alochisthunna..."
                    SessionState.SPEAKING -> "Matladuthunna..."
                    SessionState.AWAITING_CONFIRMATION -> "Confirm chey"
                    SessionState.EXECUTING -> "Open chesthunna..."
                    SessionState.ERROR -> "Problem"
                },
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
            )
            TextButton(onClick = openSettings) { Text("Settings") }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Status.entries.forEach { s ->
                FilterChip(vm.data.status == s, { vm.update { it.copy(status = s) } }, { Text(s.label) })
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), list, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (messages.isEmpty()) item { Text("Hi! \"help\" ani type chey leda mic nokku.") }
            items(messages) { m ->
                Box(Modifier.fillMaxWidth(), if (m.fromUser) Alignment.CenterEnd else Alignment.CenterStart) {
                    Card(
                        Modifier.widthIn(max = 300.dp),
                        colors = if (m.fromUser) {
                            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                        } else {
                            CardDefaults.cardColors()
                        },
                    ) { Text(m.text, Modifier.padding(10.dp)) }
                }
            }
        }
        if (vm.thinking) Text("Alochisthunna...")
        vm.notice?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (denied) Text("Mic permission ledu. Type cheyyachu, leda phone settings lo allow chey.")
        vm.pending?.let { Confirm(it.summary, vm::confirm, vm::cancel) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(input, { input = it }, Modifier.weight(1f), placeholder = { Text("Type chey...") }, maxLines = 3)
            TextButton(onClick = { vm.send(input); input = "" }, enabled = input.isNotBlank()) { Text("Send") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                val granted = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                if (granted) vm.listen() else mic.launch(Manifest.permission.RECORD_AUDIO)
            }) { Text(if (vm.state == SessionState.SPEAKING) "Interrupt" else "Mic") }
            OutlinedButton(onClick = vm::stop, enabled = vm.state != SessionState.IDLE) { Text("Stop") }
        }
    }
}

@Composable
private fun Confirm(text: String, yes: () -> Unit, no: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.padding(10.dp)) {
            Text(text)
            Row {
                TextButton(onClick = yes) { Text("Confirm") }
                TextButton(onClick = no) { Text("Cancel") }
            }
        }
    }
}

@Composable
private fun Toggle(title: String, detail: String, value: Boolean, change: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title)
            if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodySmall)
        }
        Switch(value, change)
    }
}

@Composable
private fun SettingsScreen(vm: Brain, back: () -> Unit) {
    val context = LocalContext.current
    val data = vm.data
    val s = data.settings
    var confirmDelete by remember { mutableStateOf(false) }
    var exportNote by remember { mutableStateOf("") }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            exportNote = runCatching {
                context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(vm.data.toJson(includeSecrets = false).toString(2).toByteArray()) }
                "Export ayyindi."
            }.getOrDefault("Export fail ayyindi.")
        }
    }
    fun set(change: (Settings) -> Settings) = vm.update { it.copy(settings = change(it.settings)) }

    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TextButton(onClick = back) { Text("← Back") }
        Text("Always available", style = MaterialTheme.typography.titleLarge)
        Text(
            "Bubble, popup, inka Instagram/WhatsApp lopala navigate cheyyadaniki Accessibility permission kavali. " +
                "Command ichinappudu matrame BOB screen chadivi nokkutundi. Send/call/pay ni eppudu nokkadu.",
        )
        Button(onClick = { context.startActivity(Intent(SystemSettings.ACTION_ACCESSIBILITY_SETTINGS)) }) {
            Text("Enable BOB floating assistant")
        }
        Text(
            if (BobOverlayService.instance != null) {
                "Bubble ON."
            } else {
                "Bubble OFF. Android 13+ lo toggle grey ga unte: App info → ⋮ → Allow restricted settings."
            },
        )
        HorizontalDivider()
        Text("AI conversation (optional)", style = MaterialTheme.typography.titleLarge)
        Toggle("Gemini AI vaadu", "Off unte BOB antha phone lone, fixed commands matrame.", s.aiEnabled) { v -> set { it.copy(aiEnabled = v) } }
        if (s.aiEnabled) {
            Text(
                "Artham kaani messages, recent chat (memory, numbers, messages kakunda) Google ki velthayi. " +
                    "Free key aithe Google aa data ni products improve cheyyadaniki vaadutundi, reviewers chadavachu. " +
                    "Sensitive vishayalu cheppaku. Free key: aistudio.google.com → Get API key.",
                style = MaterialTheme.typography.bodySmall,
            )
            OutlinedTextField(
                s.apiKey, { v -> set { it.copy(apiKey = v.trim()) } }, Modifier.fillMaxWidth(),
                label = { Text("Gemini API key") }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
            )
            OutlinedTextField(
                s.model, { v -> set { it.copy(model = v.trim()) } }, Modifier.fillMaxWidth(),
                label = { Text("Model") }, singleLine = true,
            )
        }
        HorizontalDivider()
        Text("Voice", style = MaterialTheme.typography.titleLarge)
        Toggle("Replies matladali", "", s.speakReplies) { v -> set { it.copy(speakReplies = v) } }
        Toggle("Continuous session", "Reply tarvatha malli vintundi. Stop tho aapu.", s.continuous) { v -> set { it.copy(continuous = v) } }
        Toggle(
            "Prefer online speech service",
            "Off unte offline recognition prefer chestundi. Phone speech provider batti audio network ki vellachu.",
            s.systemRecognizer,
        ) { v -> set { it.copy(systemRecognizer = v) } }
        Text("Speed %.1f".format(s.rate))
        Slider(s.rate, { v -> set { it.copy(rate = v) } }, valueRange = 0.5f..2f)
        Text("Pitch %.1f".format(s.pitch))
        Slider(s.pitch, { v -> set { it.copy(pitch = v) } }, valueRange = 0.5f..2f)
        Text(
            "Natural Telugu voice kosam installed Telugu TTS voices anni list chesthunnam. Network voice quality better undochu; audio provider policy batti internet use avvachu.",
            style = MaterialTheme.typography.bodySmall,
        )
        OutlinedButton(onClick = {
            runCatching { context.startActivity(Intent(SystemSettings.ACTION_TTS_SETTINGS)) }
        }) { Text("Open phone Text-to-Speech settings") }
        val voices = remember { vm.voices() }
        if (voices.isEmpty()) {
            Text("Installed Telugu voice dorakaledu. TTS settings lo Telugu voice data install chey.")
        } else {
            (listOf("") + voices).forEach { name ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(s.voice == name, { set { it.copy(voice = name) } })
                    Text(name.ifEmpty { "Default" })
                }
            }
        }

        HorizontalDivider()
        Text("Privacy", style = MaterialTheme.typography.titleLarge)
        Text("AI off unte BOB internet vaadadu. Voice recognition Android system speech provider dwara jarugutundi; provider settings batti audio network ki vellachu. Local app data encrypted ga untundi.")
        Toggle("Memory pause", "Kotha facts save cheyyadu.", data.memoryPaused) { v -> vm.update { it.copy(memoryPaused = v) } }
        Text("Gurthunnavi (${data.memories.size})")
        data.memories.forEach { item ->
            key(item.id) {
                var text by remember(item.value) { mutableStateOf(item.value) }
                OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth())
                Row {
                    TextButton(
                        onClick = { vm.memory.update(item.id, text) },
                        enabled = text.isNotBlank() && text != item.value,
                    ) { Text("Save") }
                    TextButton(onClick = { vm.memory.delete(item.id) }) { Text("Delete") }
                }
            }
        }
        OutlinedButton(onClick = { vm.memory.clear() }, enabled = data.memories.isNotEmpty()) { Text("Delete all memories") }
        OutlinedButton(onClick = { export.launch("bob-export.json") }) { Text("Export (file encrypted kaadu)") }
        if (exportNote.isNotEmpty()) Text(exportNote)
        OutlinedButton(onClick = { vm.update { it.copy(messages = emptyList()) } }) { Text("Clear chat history") }
        Button(onClick = { if (confirmDelete) vm.deleteEverything() else confirmDelete = true; }) {
            Text(if (confirmDelete) "Malli nokku: antha delete" else "Delete all data")
        }
    }
}
