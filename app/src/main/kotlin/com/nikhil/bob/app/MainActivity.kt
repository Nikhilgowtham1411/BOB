package com.nikhil.bob.app

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings as SystemSettings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nikhil.bob.BuildConfig
import com.nikhil.bob.core.Channel
import com.nikhil.bob.core.SessionState
import com.nikhil.bob.core.Status

// Retro-future palette: deep navy, cyan and violet.
private val Night = Color(0xFF050914)
private val Panel = Color(0xFF10182A)
private val Edge = Color(0xFF2B4564)
private val Cyan = Color(0xFF55E7FF)
private val Violet = Color(0xFFD18BFF)
private val Ink = Color(0xFFEAF4FF)
private val Dim = Color(0xFFA9BCDB)
private val Danger = Color(0xFFFF8A9B)

class MainActivity : ComponentActivity() {
    private val vm by lazy { Brain.get(this) }
    private var asking: String? = null
    private val ask = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        asking = null
        vm.permissionAnswered(ok)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val askMic = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
        if (intent.getBooleanExtra(ASK_MIC, false)) askMic.launch(Manifest.permission.RECORD_AUDIO)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Cyan, onPrimary = Color(0xFF00151B), secondary = Violet, background = Night,
                    surface = Panel, onSurface = Ink, surfaceVariant = Color(0xFF18243A), onSurfaceVariant = Dim,
                    error = Danger, onBackground = Ink,
                ),
            ) {
                Surface(Modifier.fillMaxSize(), color = Night) {
                    var settings by rememberSaveable { mutableStateOf(false) }
                    val request = vm.permissionRequest
                    LaunchedEffect(request) {
                        if (request != null && asking == null) {
                            asking = request
                            ask.launch(request)
                        }
                    }
                    Box(Modifier.safeDrawingPadding().padding(horizontal = 14.dp, vertical = 8.dp)) {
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

    override fun onStart() {
        super.onStart()
        vm.appVisible = true
    }

    // The microphone is never used while the app is off screen.
    override fun onStop() {
        super.onStop()
        vm.appVisible = false
        vm.stopListening()
    }

    companion object {
        const val ASK_MIC = "ask_mic"
    }
}

private fun status(state: SessionState) = when (state) {
    SessionState.IDLE, SessionState.INTERRUPTED -> "On-device · Ready"
    SessionState.LISTENING -> "Vintunna..."
    SessionState.TRANSCRIBING, SessionState.THINKING -> "Alochisthunna..."
    SessionState.SPEAKING -> "Matladuthunna..."
    SessionState.AWAITING_CONFIRMATION -> "Confirmation kavali"
    SessionState.EXECUTING -> "Chesthunna..."
    SessionState.ERROR -> "Avvaledu"
}

/** The BOB mark. It pulses only while something is happening. */
@Composable
private fun Orb(state: SessionState) {
    val busy = state == SessionState.LISTENING || state == SessionState.EXECUTING || state == SessionState.SPEAKING
    val pulse = if (busy) {
        rememberInfiniteTransition(label = "orb").animateFloat(
            0.88f, 1.08f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "pulse",
        ).value
    } else {
        1f
    }
    Box(
        Modifier.size(44.dp).scale(pulse).background(Brush.linearGradient(listOf(Violet, Cyan)), CircleShape),
        contentAlignment = Alignment.Center,
    ) { Text("✦", color = Night, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun Chip(text: String, selected: Boolean = false, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) Color(0xFF173849) else Panel,
        border = BorderStroke(1.dp, if (selected) Cyan else Edge),
    ) {
        Text(
            text, Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            color = if (selected) Cyan else Dim, style = MaterialTheme.typography.labelLarge,
        )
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
    fun submit() {
        if (input.isNotBlank()) {
            vm.send(input)
            input = ""
        }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Orb(vm.state)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("BOB ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    if (vm.thinking) "AI alochisthundi..." else status(vm.state), style = MaterialTheme.typography.labelMedium,
                    color = if (vm.state == SessionState.ERROR) Danger else Cyan,
                )
            }
            TextButton(onClick = openSettings, modifier = Modifier.semantics { contentDescription = "Settings" }) {
                Text("⚙", fontSize = 24.sp, color = Violet)
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Status.entries.forEach { s -> Chip(s.label, vm.data.status == s) { vm.update { it.copy(status = s) } } }
        }
        if (messages.isEmpty()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Cheppu. Em cheyyali?", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                if (!vm.modelReady) {
                    Chip("AI brain inka ledu. Add cheyyadaniki nokku", selected = true) { openSettings() }
                }
                Text("Tap chesi try chey:", color = Dim)
                // Every example runs a real, harmless command.
                listOf("torch on", "5 minutes timer", "open downloads", "youtube open chey", "help").forEach { example ->
                    Chip(example) { vm.send(example) }
                }
                Text("Messages ki: \"send hello to Amma\", \"Rahul ki late avthundi ani cheppu\"", color = Violet)
            }
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), list, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(messages) { m -> Bubble(m) }
            }
        }
        vm.notice?.let { Text(it, color = Danger) }
        if (denied) Text("Mic permission ledu. Type cheyyachu; phone settings lo allow cheyochu.", color = Danger)
        if (vm.choices.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { vm.choices.forEach { name -> Chip(name) { vm.send(name) } } }
        }
        vm.pending?.let { Confirm(it.summary, vm::confirm, vm::cancel) }

        val busy = vm.state == SessionState.LISTENING || vm.state == SessionState.TRANSCRIBING || vm.state == SessionState.SPEAKING
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                input, { input = it }, Modifier.weight(1f),
                placeholder = { Text("Ask BOB anything...", color = Dim) },
                maxLines = 4, shape = RoundedCornerShape(26.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { submit() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Panel, unfocusedContainerColor = Panel,
                    focusedBorderColor = Cyan, unfocusedBorderColor = Edge,
                ),
            )
            Spacer(Modifier.width(8.dp))
            // One button: send what is typed, stop what is happening, or start the mic.
            val label = if (input.isNotBlank()) "Send" else if (busy) "Stop" else "Mic"
            Box(
                Modifier.size(58.dp).background(Brush.linearGradient(listOf(Violet, Cyan)), CircleShape)
                    .clickable {
                        when (label) {
                            "Send" -> submit()
                            "Stop" -> vm.stop()
                            else -> if (context.granted(Manifest.permission.RECORD_AUDIO)) vm.listen() else mic.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) { Text(label, color = Night, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun Bubble(m: Message) {
    val shape = RoundedCornerShape(
        topStart = 20.dp, topEnd = 20.dp,
        bottomStart = if (m.fromUser) 20.dp else 6.dp, bottomEnd = if (m.fromUser) 6.dp else 20.dp,
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.fromUser) Arrangement.End else Arrangement.Start) {
        Text(
            m.text,
            Modifier.fillMaxWidth(0.86f).wrapContentWidth(if (m.fromUser) Alignment.End else Alignment.Start)
                .background(if (m.fromUser) Color(0xFF2A3570) else Panel, shape)
                .border(1.dp, if (m.fromUser) Color(0xFF5865A8) else Edge, shape)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
private fun Confirm(text: String, yes: () -> Unit, no: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text(text)
            Row {
                TextButton(onClick = yes) { Text("Confirm") }
                TextButton(onClick = no) { Text("Cancel") }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(20.dp))
            .border(1.dp, Edge, RoundedCornerShape(20.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Cyan, fontWeight = FontWeight.Bold)
        content()
    }
}

@Composable
private fun Toggle(title: String, detail: String, value: Boolean, change: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title)
            if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodySmall, color = Dim)
        }
        Switch(value, change)
    }
}

private const val MODEL_PAGE = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/tree/main"

@Composable
private fun ModelSection(vm: Brain) {
    val context = LocalContext.current
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::importModel) }
    Section("AI brain (phone lone)") {
        Text(if (vm.modelReady) "Model ready. Free ga matladochu." else "Model ledu: fixed commands matrame artham avuthayi.")
        if (!vm.modelReady) {
            Text(
                "1. Model page open chey\n2. gemma-4-E2B-it.litertlm (2.6 GB) download chey\n3. Ikkadiki vachi file select chey\n" +
                    "Phone lo 6 GB khali undali (copy ayyaka download file delete cheyochu).",
                style = MaterialTheme.typography.bodySmall, color = Dim,
            )
            OutlinedButton(onClick = {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(MODEL_PAGE))) }
            }) { Text("1. Model page open (browser)") }
        }
        Button(onClick = { pick.launch(arrayOf("*/*")) }) { Text(if (vm.modelReady) "Model marchu" else "Model file select chey") }
        vm.modelNote?.let { Text(it, color = Cyan) }
        if (vm.modelReady) TextButton(onClick = vm::deleteModel) { Text("Model delete") }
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
                context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(vm.data.toJson().toString(2).toByteArray()) }
                "Export ayyindi."
            }.getOrDefault("Export fail ayyindi.")
        }
    }
    fun set(change: (Settings) -> Settings) = vm.update { it.copy(settings = change(it.settings)) }

    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = back) { Text("← Back") }
        ModelSection(vm)
        Section("Messages") {
            Text("App peru cheppakapothe deni nunchi pampali?")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Channel.entries.forEach { c -> Chip(c.label, s.channel == c) { set { it.copy(channel = c) } } }
            }
            Text(
                "\"Send\" cheppagane velthundi, malli adagadu. SMS ki carrier charges untayi. WhatsApp ki bubble ON undali; " +
                    "automation WhatsApp terms ki virudhdham kaavachu.",
                style = MaterialTheme.typography.bodySmall, color = Dim,
            )
        }
        Section("Floating assistant") {
            Text(if (BobOverlayService.instance != null) "Bubble ON." else "Bubble OFF.")
            Button(onClick = { context.startActivity(Intent(SystemSettings.ACTION_ACCESSIBILITY_SETTINGS)) }) {
                Text("Accessibility settings")
            }
            Text(
                "Permission toggle grey ga unte, leda SMS permission block ayithe: App info → ⋮ → Allow restricted settings.",
                style = MaterialTheme.typography.bodySmall, color = Dim,
            )
            OutlinedButton(
                onClick = {
                    context.startActivity(
                        Intent(SystemSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                    )
                },
            ) { Text("App info / permissions") }
        }
        Section("Voice") {
            Toggle("Replies matladali", "", s.speakReplies) { v -> set { it.copy(speakReplies = v) } }
            Toggle("Continuous session", "Reply tarvatha malli vintundi.", s.continuous) { v -> set { it.copy(continuous = v) } }
            Text("Mic phone lo unna offline speech recognition ne vaadutundi (Android 12+).", color = Dim)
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
        }
        Section("Privacy & memory") {
            Text("BOB ki internet permission ledu. Data ee phone lo encrypted ga untundi. Speech engines vaati settings prakaram panichestayi.")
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
            Button(onClick = { if (confirmDelete) vm.deleteEverything() else confirmDelete = true }) {
                Text(if (confirmDelete) "Malli nokku: antha delete" else "Delete all data")
            }
        }
    }
}
