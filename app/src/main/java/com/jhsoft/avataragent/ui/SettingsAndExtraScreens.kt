package com.jhsoft.avataragent.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhsoft.avataragent.agent.*

@Composable
fun ChatSectionScreen(
    selectedCharacter: AvatarCharacter,
    selectedMode: CompanionMode,
    messages: List<ChatMessage>,
    activeQuiz: QuizCardData?,
    activeNote: NoteCardData?,
    onDismissOverlay: () -> Unit,
    onClearChat: () -> Unit,
    onPickDocument: () -> Unit,
    onSendText: (String) -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    var selectedQuizOption by remember(activeQuiz) { mutableStateOf<Int?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF070A12))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${selectedCharacter.displayName} • ${selectedMode.labelBn}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF38BDF8)
            )
            IconButton(onClick = onClearChat) {
                Icon(Icons.Default.Delete, contentDescription = "Clear Chat", tint = Color(0xFFF87171))
            }
        }
        Spacer(Modifier.height(6.dp))

        if (activeQuiz != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("কুইজ (Teacher Mode)", color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        IconButton(onClick = onDismissOverlay, modifier = Modifier.size(22.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                    Text(activeQuiz.question, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    activeQuiz.options.forEachIndexed { idx, opt ->
                        val bg = when {
                            selectedQuizOption == null -> Color(0xFF334155)
                            idx == activeQuiz.correctIndex -> Color(0xFF16A34A)
                            idx == selectedQuizOption -> Color(0xFFDC2626)
                            else -> Color(0xFF334155)
                        }
                        Button(
                            onClick = { selectedQuizOption = idx },
                            colors = ButtonDefaults.buttonColors(containerColor = bg),
                            modifier = Modifier.fillMaxWidth().height(34.dp)
                        ) { Text(opt, fontSize = 12.sp, color = Color.White) }
                    }
                }
            }
        } else if (activeNote != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(activeNote.title, color = Color(0xFFFBBF24), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        IconButton(onClick = onDismissOverlay, modifier = Modifier.size(22.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                    Text(activeNote.body, color = Color.White, fontSize = 12.sp)
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages) { msg ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (msg.role == "user") Color(0xFF1E293B) else Color(0xFF0C4A6E)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = if (msg.role == "user") "আপনি" else "${msg.characterName} (${msg.emotion})",
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF38BDF8),
                            fontSize = 12.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(text = msg.text, color = Color.White)
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = onPickDocument,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1E293B))
            ) {
                Icon(Icons.Default.AttachFile, contentDescription = "Read PDF/Doc", tint = Color.White)
            }
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("বাংলায় বা ইংরেজিতে লিখুন...", fontSize = 13.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(24.dp)
            )
            IconButton(
                onClick = {
                    if (inputText.isNotBlank()) {
                        onSendText(inputText.trim())
                        inputText = ""
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0284C7))
            ) {
                Icon(Icons.Default.Send, contentDescription = "Send", tint = Color.White)
            }
        }
    }
}

@Composable
fun PinLockScreen(onVerify: (String) -> Boolean) {
    var pin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF050811))
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Default.Lock, contentDescription = "Locked", tint = Color(0xFF38BDF8), modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(12.dp))
        Text("Jemi Privacy Lock", style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = pin,
            onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin = it },
            label = { Text("৪-ডিজিটের PIN দিন") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true
        )
        if (errorMsg.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(errorMsg, color = Color(0xFFF87171))
        }
        Spacer(Modifier.height(16.dp))
        Button(onClick = {
            if (!onVerify(pin)) {
                errorMsg = "ভুল PIN! আবার চেষ্টা করুন।"
                pin = ""
            }
        }) {
            Text("Unlock")
        }
    }
}

@Composable
fun MemoryScreen(
    memories: List<String>,
    onAddMemory: (String) -> Unit,
    onDeleteMemory: (Int) -> Unit,
    onGenerateMoodJournal: () -> Unit
) {
    var newFact by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Personal Memory", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                FilledTonalButton(onClick = onGenerateMoodJournal) {
                    Text("Daily Mood", fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newFact,
                    onValueChange = { newFact = it },
                    placeholder = { Text("নতুন তথ্য মনে রাখতে লিখুন...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = {
                    if (newFact.isNotBlank()) {
                        onAddMemory(newFact.trim())
                        newFact = ""
                    }
                }) { Text("Add") }
            }
        }

        itemsIndexed(memories) { index, fact ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = fact, color = Color.White, modifier = Modifier.weight(1f))
                    IconButton(onClick = { onDeleteMemory(index) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFF87171))
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    selectedCharacter: AvatarCharacter,
    selectedMode: CompanionMode,
    bondLevel: Int,
    bgMode: String,
    languageTag: String,
    isCallMode: Boolean,
    isVisionMode: Boolean,
    isShakeEnabled: Boolean,
    isFloatingEnabled: Boolean,
    macros: List<VoiceMacro>,
    debugLogs: List<String>,
    config: AgentConfig,
    pinEnabled: Boolean,
    onSelectCharacter: (AvatarCharacter) -> Unit,
    onSelectMode: (CompanionMode) -> Unit,
    onSelectBgMode: (String) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onToggleCallMode: (Boolean) -> Unit,
    onToggleVisionMode: (Boolean) -> Unit,
    onToggleShake: (Boolean) -> Unit,
    onToggleFloating: (Boolean) -> Unit,
    onAddMacro: (String, String) -> Unit,
    onDeleteMacro: (Int) -> Unit,
    onClearLogs: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    downloadedPackIds: Set<String> = emptySet(),
    packProgress: Map<String, Float> = emptyMap(),
    onDownloadPack: (AvatarCharacter) -> Unit = {},
    onDeletePack: (AvatarCharacter) -> Unit = {},
    memories: List<String> = emptyList(),
    onAddMemory: (String) -> Unit = {},
    onDeleteMemory: (Int) -> Unit = {},
    onGenerateMoodJournal: () -> Unit = {},
    onPlayAction: (String) -> Unit,
    onResetCamera: () -> Unit,
    onTogglePin: (Boolean, String) -> Unit,
    onTestApiKey: (AgentConfig) -> Unit,
    onSaveConfig: (AgentConfig) -> Unit
) {
    val ctx = LocalContext.current
    var provider by remember(config) { mutableStateOf(config.provider) }
    var apiKey by remember(config) { mutableStateOf(config.apiKey) }
    var elevenLabsKey by remember(config) { mutableStateOf(config.elevenLabsKey) }
    var webhookUrl by remember(config) { mutableStateOf(config.webhookUrl) }
    var modelName by remember(config) { mutableStateOf(config.modelName) }
    var baseUrl by remember(config) { mutableStateOf(config.baseUrl) }
    var enableWebSearch by remember(config) { mutableStateOf(config.enableWebSearch) }
    var useLiveAudio by remember(config) { mutableStateOf(config.useLiveAudio) }
    var enableDailyCheckIn by remember(config) { mutableStateOf(config.enableDailyCheckIn) }

    var isPinOn by remember(pinEnabled) { mutableStateOf(pinEnabled) }
    var pinInput by remember { mutableStateOf("") }
    var macroTrigger by remember { mutableStateOf("") }
    var macroInstr by remember { mutableStateOf("") }
    var showDebugLogs by remember { mutableStateOf(false) }
    var openCategory by remember { mutableStateOf<String?>(null) }
    BackHandler(enabled = openCategory != null) { openCategory = null }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Jemi Settings (Bond Lv.$bondLevel)", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        when (openCategory) {
            "character" -> {
                CategoryBackRow("ক্যারেক্টার") { openCategory = null }
        Text("মূল ও দ্বিতীয় ক্যারেক্টার", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AvatarCatalog.characters.filter { it.category != CharacterCategory.EXPERIMENTAL }.forEach { charItem ->
                val isSelected = charItem.id == selectedCharacter.id
                Card(
                    onClick = { onSelectCharacter(charItem) },
                    colors = CardDefaults.cardColors(containerColor = if (isSelected) Color(0xFF0284C7) else Color(0xFF1E293B)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("${charItem.displayName} (${charItem.format.name})", fontWeight = FontWeight.Bold, color = Color.White)
                        Text(charItem.roleTitle, style = MaterialTheme.typography.bodySmall, color = Color(0xFFCBD5E1))
                        if (charItem.pack != null && charItem.id !in downloadedPackIds) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Pack download হয়নি", style = MaterialTheme.typography.bodySmall, color = Color(0xFFFBBF24))
                                OutlinedButton(onClick = { onDownloadPack(charItem) }) { Text("Download", fontSize = 12.sp) }
                            }
                        }
                    }
                }
            }
        }
        Text("কথা বলার মোড", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        LazyRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(CompanionMode.entries.toList()) { mode ->
                FilterChip(selected = mode == selectedMode, onClick = { onSelectMode(mode) }, label = { Text(mode.labelBn, fontSize = 11.sp) })
            }
        }
        val experimentalCharacters = AvatarCatalog.characters.filter { it.category == CharacterCategory.EXPERIMENTAL }
        if (experimentalCharacters.isNotEmpty()) {
            Text("Experimental ক্যারেক্টার", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text("Download করে Select করলেই Home-এ সেই ক্যারেক্টার দেখাবে। \u201cPack মুছুন\u201d দিলে শুধু model file মোছা হয়, ক্যারেক্টার সিলেক্ট বদলায় না।", style = MaterialTheme.typography.bodySmall, color = Color(0xFF94A3B8))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                experimentalCharacters.forEach { charItem ->
                    val isDownloaded = charItem.id in downloadedPackIds
                    val isSelected = charItem.id == selectedCharacter.id
                    val prog = packProgress[charItem.id]
                    val sizeMb = "%.1f MB".format((charItem.pack?.sizeBytes ?: 0L) / 1_048_576.0)
                    Card(
                        onClick = { onSelectCharacter(charItem) },
                        colors = CardDefaults.cardColors(containerColor = if (isSelected) Color(0xFF0284C7) else Color(0xFF1E293B)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${charItem.displayName} (${charItem.format.name}) • $sizeMb", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
                                    Text(charItem.roleTitle, style = MaterialTheme.typography.bodySmall, color = Color(0xFFCBD5E1))
                                    Text(
                                        when {
                                            prog != null -> "Download হচ্ছে\u2026 %.0f%%".format(prog * 100)
                                            isSelected && isDownloaded -> "বর্তমান ক্যারেক্টার"
                                            isDownloaded -> "Download সম্পূর্ণ — Select করুন"
                                            else -> "এখনো download হয়নি — কার্ডে tap করলে download শুরু হবে"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF94A3B8)
                                    )
                                }
                            }
                            if (prog != null) {
                                LinearProgressIndicator(
                                    progress = { prog },
                                    modifier = Modifier.fillMaxWidth().height(5.dp),
                                    color = Color(0xFF38BDF8),
                                    trackColor = Color(0xFF334155)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (isSelected && isDownloaded) {
                                    Button(onClick = { onSelectCharacter(charItem) }, enabled = false) {
                                        Text("Selected", fontSize = 12.sp)
                                    }
                                } else if (isDownloaded) {
                                    Button(onClick = { onSelectCharacter(charItem) }) {
                                        Text("Select করুন", fontSize = 12.sp)
                                    }
                                    OutlinedButton(onClick = { onDeletePack(charItem) }, enabled = prog == null) {
                                        Text("Pack মুছুন", fontSize = 12.sp)
                                    }
                                } else {
                                    Button(onClick = { onDownloadPack(charItem) }, enabled = prog == null) {
                                        Text(if (prog != null) "Download হচ্ছে\u2026" else "Download করুন", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
            }
            "memory" -> {
                CategoryBackRow("মেমোরি") { openCategory = null }
                Box(modifier = Modifier.fillMaxWidth().height(620.dp)) {
                    MemoryScreen(
                        memories = memories,
                        onAddMemory = onAddMemory,
                        onDeleteMemory = onDeleteMemory,
                        onGenerateMoodJournal = onGenerateMoodJournal
                    )
                }
            }
            "voice" -> {
                CategoryBackRow("ভয়েস, স্টেজ ও অটোমেশন") { openCategory = null }
        Text("স্টেজ ব্যাকগ্রাউন্ড ও ভাষা", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf("studio" to "Studio", "cyber" to "Cyber", "warm" to "Warm", "ar" to "AR Cam")) { (id, label) ->
                FilterChip(selected = bgMode == id, onClick = { onSelectBgMode(id) }, label = { Text(label, fontSize = 11.sp) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = languageTag == "bn-BD", onClick = { onSelectLanguage("bn-BD") }, label = { Text("বাংলা (bn-BD)") })
            FilterChip(selected = languageTag == "en-US", onClick = { onSelectLanguage("en-US") }, label = { Text("English (en-US)") })
        }
        Text("ভয়েস, সেন্সর ও ওভারলে কন্ট্রোল", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        SettingSwitchRow("Hands-free Call Mode", "কথা বলা শেষ হলে অটোমেটিক আবার শুনবে", isCallMode, onToggleCallMode)
        SettingSwitchRow("Live Camera Vision", "ক্যামেরা দিয়ে বই বা দৃশ্য দেখে উত্তর দেবে", isVisionMode, onToggleVisionMode)
        SettingSwitchRow("Shake-to-Talk", "ফোন ঝাঁকালে সরাসরি কথা শোনা শুরু হবে", isShakeEnabled, onToggleShake)
        SettingSwitchRow("Floating Character Overlay", "অন্য অ্যাপের ওপর ক্যারেক্টার বাবল ভাসবে", isFloatingEnabled, onToggleFloating)

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf("wave" to "হাই", "bye" to "টাটা", "salute" to "সেলুট", "laugh" to "হাসো", "dance" to "নাচ", "bow" to "সালাম", "nod" to "হ্যাঁ")) { (act, label) ->
                OutlinedButton(onClick = { onPlayAction(act) }, contentPadding = PaddingValues(horizontal = 10.dp)) {
                    Text(label, fontSize = 12.sp)
                }
            }
            item {
                OutlinedButton(onClick = onResetCamera, contentPadding = PaddingValues(horizontal = 10.dp)) {
                    Text("Reset Cam", fontSize = 12.sp)
                }
            }
        }

        HorizontalDivider(color = Color(0xFF334155))
        SettingSwitchRow("Daily Check-in Notifications", "প্রতিদিন ক্যারেক্টারের খোঁজখবর নেওয়া মেসেজ", enableDailyCheckIn) { enableDailyCheckIn = it }
        Text("Voice Macros & Routines", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        macros.forEachIndexed { idx, mac ->
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(mac.trigger, fontWeight = FontWeight.Bold, color = Color(0xFF38BDF8), fontSize = 13.sp)
                        Text(mac.instruction, color = Color(0xFFCBD5E1), fontSize = 11.sp)
                    }
                    IconButton(onClick = { onDeleteMacro(idx) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFF87171))
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(value = macroTrigger, onValueChange = { macroTrigger = it }, label = { Text("ট্রিগার") }, modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(value = macroInstr, onValueChange = { macroInstr = it }, label = { Text("কী করবে") }, modifier = Modifier.weight(1.4f), singleLine = true)
        }
        Button(onClick = {
            if (macroTrigger.isNotBlank() && macroInstr.isNotBlank()) {
                onAddMacro(macroTrigger, macroInstr)
                macroTrigger = ""; macroInstr = ""
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("Add Voice Macro") }

        HorizontalDivider(color = Color(0xFF334155))
            }
            "ai" -> {
                CategoryBackRow("AI ও Keys") { openCategory = null }
        Text("AI Provider & Keys", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = provider == AiProvider.GEMINI,
                onClick = { provider = AiProvider.GEMINI; baseUrl = "https://generativelanguage.googleapis.com"; modelName = "gemini-2.5-flash" },
                label = { Text("Gemini API") }
            )
            FilterChip(
                selected = provider == AiProvider.OPENAI_COMPATIBLE,
                onClick = { provider = AiProvider.OPENAI_COMPATIBLE; baseUrl = "https://openrouter.ai/api/v1"; modelName = "openai/gpt-4o-mini" },
                label = { Text("OpenAI Compatible") }
            )
        }
        OutlinedTextField(value = apiKey, onValueChange = { apiKey = it }, label = { Text("Gemini / AI API Key (Encrypted)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = elevenLabsKey, onValueChange = { elevenLabsKey = it }, label = { Text("ElevenLabs Key (Optional Neural Bengali)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = webhookUrl, onValueChange = { webhookUrl = it }, label = { Text("Webhook / n8n / r8-atg Bridge URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = modelName, onValueChange = { modelName = it }, label = { Text("Model Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = baseUrl, onValueChange = { baseUrl = it }, label = { Text("Base URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true)

        if (provider == AiProvider.GEMINI) {
            SettingSwitchRow("Gemini Live Multimodal Audio", "রিয়েল-টাইম WebSocket ভয়েস স্ট্রিমিং", useLiveAudio) { useLiveAudio = it }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { onTestApiKey(AgentConfig(provider = provider, apiKey = apiKey.trim(), modelName = modelName.trim(), baseUrl = baseUrl.trim())) },
                modifier = Modifier.weight(1f)
            ) { Text("Test API Key") }
            Button(
                onClick = {
                    onSaveConfig(
                        AgentConfig(
                            provider = provider,
                            apiKey = apiKey.trim(),
                            elevenLabsKey = elevenLabsKey.trim(),
                            webhookUrl = webhookUrl.trim(),
                            modelName = modelName.trim(),
                            baseUrl = baseUrl.trim(),
                            enableWebSearch = enableWebSearch,
                            useLiveAudio = useLiveAudio,
                            enableDailyCheckIn = enableDailyCheckIn
                        )
                    )
                },
                modifier = Modifier.weight(1f)
            ) { Text("Save Settings") }
        }

        HorizontalDivider(color = Color(0xFF334155))
            }
            "privacy" -> {
                CategoryBackRow("Privacy, Backup ও Permissions") { openCategory = null }
        Text("পাওয়ার এজেন্ট পারমিশন", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }, modifier = Modifier.weight(1f)) {
                Text("Notifications", fontSize = 11.sp)
            }
            OutlinedButton(onClick = { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }, modifier = Modifier.weight(1f)) {
                Text("Accessibility", fontSize = 11.sp)
            }
            OutlinedButton(onClick = { ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))) }, modifier = Modifier.weight(1f)) {
                Text("Overlay", fontSize = 11.sp)
            }
        }
        Text("ব্যাকআপ ও রিস্টোর (JSON)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onExportBackup, modifier = Modifier.weight(1f)) { Text("Export Backup") }
            OutlinedButton(onClick = onImportBackup, modifier = Modifier.weight(1f)) { Text("Restore Backup") }
        }

        HorizontalDivider(color = Color(0xFF334155))
        Text("প্রাইভেসি ও নোটিফিকেশন", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        SettingSwitchRow("Privacy PIN Lock", "অ্যাপ খোলার সময় ৪-ডিজিটের PIN চাইবে", isPinOn) { checked ->
            isPinOn = checked
            if (!checked) onTogglePin(false, "")
        }
        if (isPinOn) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pinInput = it },
                    label = { Text("নতুন ৪-ডিজিট PIN") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = { if (pinInput.length == 4) { onTogglePin(true, pinInput); pinInput = "" } }) { Text("Set PIN") }
            }
        }

        HorizontalDivider(color = Color(0xFF334155))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Built-in Debug Log (${debugLogs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = { showDebugLogs = !showDebugLogs }) { Text(if (showDebugLogs) "Hide" else "Show") }
                TextButton(onClick = onClearLogs) { Text("Clear") }
            }
        }
        if (showDebugLogs) {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (debugLogs.isEmpty()) Text("কোনো লগ নেই।", color = Color(0xFF94A3B8), fontSize = 12.sp)
                    else debugLogs.take(30).forEach { line ->
                        Text(line, color = Color(0xFFCBD5E1), fontSize = 11.sp)
                    }
                }
            }
        }
            }
            else -> {
                Text("ক্যাটাগরি বেছে নিন", style = MaterialTheme.typography.bodySmall, color = Color(0xFF94A3B8))
                listOf(
                    Triple("character", "ক্যারেক্টার", "Jemi (মূল) · Neela · Experimental ক্যারেক্টার"),
                    Triple("memory", "মেমোরি", "আপনার তথ্য ও Daily Mood Journal"),
                    Triple("voice", "ভয়েস, স্টেজ ও অটোমেশন", "ভাষা · ব্যাকগ্রাউন্ড · কল/ভিশন · Macros"),
                    Triple("ai", "AI ও Keys", "Gemini / OpenAI provider ও API key"),
                    Triple("privacy", "Privacy, Backup ও Permissions", "PIN · Backup · Power Agent · Debug Log")
                ).forEach { (catId, catTitle, catSub) ->
                    Card(
                        onClick = { openCategory = catId },
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(catTitle, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 16.sp)
                            Text(catSub, style = MaterialTheme.typography.bodySmall, color = Color(0xFF94A3B8))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryBackRow(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = onBack) { Text("← Settings") }
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SettingSwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color(0xFF94A3B8))
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
