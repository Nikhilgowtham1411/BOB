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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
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
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFF55E7FF), onPrimary = Color(0xFF00151B),
                secondary = Color(0xFFD18BFF), background = Color(0xFF050914),
                surface = Color(0xFF10182A), onSurface = Color(0xFFEAF4FF),
                surfaceVariant = Color(0xFF18243A), onSurfaceVariant = Color(0xFFB6C8E4),
                error = Color(0xFFFF8A9B)
            )) {
                Surface(Modifier.fillMaxSize(), color = Color(0xFF050914)) {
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
    val mic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> denied = !ok; if (ok) vm.listen() }
    val list = rememberLazyListState()
    val messages = vm.data.messages
    val cyan = Color(0xFF55E7FF)
    val violet = Color(0xFFD18BFF)
    val panel = Color(0xFF10182A)
    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) list.animateScrollToItem(messages.lastIndex) }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).background(Brush.linearGradient(listOf(violet, cyan)), CircleShape), contentAlignment = Alignment.Center) {
                Text("✦", color = Color(0xFF07101D), fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("BOB", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
                Text(when (vm.state) {
                    SessionState.IDLE, SessionState.INTERRUPTED -> "● Online · Ready"
                    SessionState.LISTENING -> "● Vintunna..."
                    SessionState.TRANSCRIBING, SessionState.THINKING -> "● Alochisthunna..."
                    SessionState.SPEAKING -> "● Matladuthunna..."
                    SessionState.AWAITING_CONFIRMATION -> "● Confirmation kavali"
                    SessionState.EXECUTING -> "● Chesthunna..."
                    SessionState.ERROR -> "● Problem"
                }, style = MaterialTheme.typography.labelMedium, color = cyan)
            }
            TextButton(onClick = openSettings) { Text("⚙", fontSize = 22.sp, color = violet) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Status.entries.forEach { s ->
                val selected = vm.data.status == s
                Surface(onClick = { vm.update { it.copy(status = s) } }, shape = RoundedCornerShape(50),
                    color = if (selected) Color(0xFF173849) else panel,
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) cyan else Color(0xFF293653))) {
                    Text(s.label, Modifier.padding(horizontal = 15.dp, vertical = 9.dp),
                        color = if (selected) cyan else Color(0xFFB9C8E0), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        if (messages.isEmpty()) {
            Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF152744), Color(0xFF19152F))), RoundedCornerShape(26.dp))
                .border(1.dp, Color(0xFF344D77), RoundedCornerShape(26.dp)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("YOUR PERSONAL ASSISTANT", color = cyan, style = MaterialTheme.typography.labelSmall, letterSpacing = 2.sp)
                Text("Hey, I'm BOB ✨", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("Cheppu. Em help kavali?", color = Color(0xFFB9C8E0), style = MaterialTheme.typography.bodyLarge)
                Text("Try: “YouTube open chey” · “10 minutes timer”", color = violet, style = MaterialTheme.typography.bodySmall)
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(messages) { m ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.fromUser) Arrangement.End else Arrangement.Start) {
                    Column(Modifier.widthIn(max = 310.dp).background(
                        if (m.fromUser) Brush.linearGradient(listOf(Color(0xFF253B70), Color(0xFF34306A)))
                        else Brush.linearGradient(listOf(Color(0xFF15243A), Color(0xFF10182A))),
                        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = if (m.fromUser) 20.dp else 5.dp, bottomEnd = if (m.fromUser) 5.dp else 20.dp))
                        .border(1.dp, if (m.fromUser) Color(0xFF5865A8) else Color(0xFF2B4564), RoundedCornerShape(20.dp)).padding(14.dp)) {
                        Text(if (m.fromUser) "YOU" else "BOB", color = if (m.fromUser) violet else cyan,
                            style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(m.text, color = Color(0xFFEAF4FF), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
        if (vm.thinking) Text("✦  Alochisthunna...", color = cyan, style = MaterialTheme.typography.labelLarge)
        vm.notice?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (denied) Text("Mic permission ledu. Type cheyyachu; Settings lo allow cheyochu.", color = Color(0xFFFFB4AB), style = MaterialTheme.typography.bodySmall)
        vm.pending?.let { Confirm(it.summary, vm::confirm, vm::cancel) }
        Row(Modifier.fillMaxWidth().background(panel, RoundedCornerShape(28.dp)).border(1.dp, Color(0xFF3D6B91), RoundedCornerShape(28.dp)).padding(6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(input, { input = it }, Modifier.weight(1f), placeholder = { Text("Ask BOB anything...", color = Color(0xFF8196B5)) },
                maxLines = 3, shape = RoundedCornerShape(22.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent,
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = cyan))
            IconButton(onClick = {
                val granted = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                if (granted) vm.listen() else mic.launch(Manifest.permission.RECORD_AUDIO)
            }) { Text(if (vm.state == SessionState.SPEAKING) "Ⅱ" else "🎙", color = cyan, fontSize = 21.sp) }
            IconButton(onClick = { if (input.isNotBlank()) { vm.send(input); input = "" } }, enabled = input.isNotBlank()) {
                Text("➤", color = if (input.isNotBlank()) violet else Color(0xFF61718A), fontSize = 23.sp)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = vm::stop, enabled = vm.state != SessionState.IDLE) { Text("STOP", color = Color(0xFFFF8A9B)) }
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
        val voices = remember { vm.voices() }
        if (voices.isEmpty()) {
            Text("Offline Telugu voice kanapadaledu. Phone TTS settings lo download chey.")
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
