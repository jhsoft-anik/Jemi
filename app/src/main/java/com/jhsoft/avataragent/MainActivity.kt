package com.jhsoft.avataragent

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.TextureView
import android.view.View
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.jhsoft.avataragent.agent.*
import com.jhsoft.avataragent.ui.*
import com.jhsoft.avataragent.voice.GeminiLiveClient
import com.jhsoft.avataragent.voice.NeuralTtsPlayer
import com.jhsoft.avataragent.voice.ShakeDetector
import com.jhsoft.avataragent.voice.VoiceAgentController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

class MainActivity : ComponentActivity() {
    private var sharedPromptState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                JivaAiRoot(
                    sharedPrompt = sharedPromptState.value,
                    onSharedPromptConsumed = { sharedPromptState.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND) {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            val sharedUri = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
            if (!sharedText.isNullOrBlank()) {
                sharedPromptState.value = "এই শেয়ার করা লেখাটি পড়ে বাংলায় সারসংক্ষেপ ও মতামত দাও:\n$sharedText"
            } else if (sharedUri != null) {
                val extracted = DocumentReaderHelper.extractTextFromUri(this, sharedUri)
                sharedPromptState.value = "এই শেয়ার করা ডকুমেন্টটি পড়ে বাংলায় সারসংক্ষেপ দাও:\n$extracted"
            }
        }
    }
}

@Composable
fun JivaAiRoot(
    sharedPrompt: String? = null,
    onSharedPromptConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs = remember { context.getSharedPreferences("jivaai_prefs", Context.MODE_PRIVATE) }
    val securityManager = remember { SecurityManager(context) }
    val memoryStore = remember { MemoryStore(context) }
    val chatHistoryStore = remember { ChatHistoryStore(context) }
    val macroManager = remember { VoiceMacroManager(context) }
    val bondManager = remember { BondManager(context) }
    val neuralTts = remember { NeuralTtsPlayer(context) }
    val scope = rememberCoroutineScope()
    val apiClient = remember { AgentApiClient() }
    val packManager = remember { ModelPackManager(context) }
    // First-run gate: setup only requires the SECOND character pack.
    // Once completed (or packs already on disk), never block the app again.
    var packsReady by remember {
        mutableStateOf(
            prefs.getBoolean("packs_setup_done", false) || packManager.requiredMissing().isEmpty()
        )
    }
    var packTick by remember { mutableIntStateOf(0) }
    var packProgress by remember { mutableStateOf<Map<String, Float>>(emptyMap()) }

    var showSplash by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(1800)
        showSplash = false
    }

    var isSetupDone by remember { mutableStateOf(prefs.getBoolean("setup_done", false)) }
    var isUnlocked by remember { mutableStateOf(!securityManager.isPinEnabled()) }

    val savedCharId = prefs.getString("selected_character_id", AvatarCatalog.characters.first().id)
    val savedModeId = prefs.getString("selected_mode_id", CompanionMode.FRIEND.id)

    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedCharacter by remember {
        mutableStateOf(AvatarCatalog.characters.find { it.id == savedCharId } ?: AvatarCatalog.characters.first())
    }
    var selectedMode by remember {
        mutableStateOf(CompanionMode.entries.find { it.id == savedModeId } ?: CompanionMode.FRIEND)
    }
    var bondLevel by remember(selectedCharacter) { mutableIntStateOf(bondManager.getLevel(selectedCharacter.id)) }
    var agentState by remember { mutableStateOf("idle") }
    var bgMode by remember { mutableStateOf("studio") }
    var languageTag by remember { mutableStateOf(prefs.getString("lang_tag", "bn-BD") ?: "bn-BD") }
    var isCallMode by remember { mutableStateOf(false) }
    var isVisionMode by remember { mutableStateOf(false) }
    var isVideoCallActive by remember { mutableStateOf(false) }
    var useFrontCamera by remember { mutableStateOf(true) }
    var isShakeEnabled by remember { mutableStateOf(prefs.getBoolean("shake_enabled", false)) }
    var isFloatingEnabled by remember { mutableStateOf(false) }

    var activeQuiz by remember { mutableStateOf<QuizCardData?>(null) }
    var activeNote by remember { mutableStateOf<NoteCardData?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var cameraTextureRef by remember { mutableStateOf<TextureView?>(null) }
    var isLiveConnected by remember { mutableStateOf(false) }

    var memories by remember { mutableStateOf(memoryStore.getAll()) }
    var macros by remember { mutableStateOf(macroManager.getAll()) }
    var debugLogs by remember { mutableStateOf(DebugLogStore.getAll()) }
    val messages = remember { mutableStateListOf<ChatMessage>().apply { addAll(chatHistoryStore.loadAll()) } }

    var config by remember {
        mutableStateOf(
            AgentConfig(
                provider = if (prefs.getString("provider", "GEMINI") == "OPENAI_COMPATIBLE")
                    AiProvider.OPENAI_COMPATIBLE else AiProvider.GEMINI,
                apiKey = securityManager.getApiKey(),
                elevenLabsKey = securityManager.getElevenLabsKey(),
                webhookUrl = prefs.getString("webhook_url", "") ?: "",
                modelName = prefs.getString("model_name", "gemini-2.5-flash") ?: "gemini-2.5-flash",
                baseUrl = prefs.getString("base_url", "https://generativelanguage.googleapis.com")
                    ?: "https://generativelanguage.googleapis.com",
                enableWebSearch = prefs.getBoolean("enable_web_search", false),
                useLiveAudio = prefs.getBoolean("use_live_audio", false),
                enableDailyCheckIn = prefs.getBoolean("enable_daily_checkin", false)
            )
        )
    }

    LaunchedEffect(config.enableDailyCheckIn) {
        CheckInWorker.schedule(context, config.enableDailyCheckIn)
    }

    DisposableEffect(lifecycleOwner, webViewRef, selectedTab) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    webViewRef?.onPause()
                    webViewRef?.evaluateJavascript("window.AvatarBridge?.setPaused(true)", null)
                }
                Lifecycle.Event.ON_RESUME -> {
                    webViewRef?.onResume()
                    webViewRef?.evaluateJavascript("window.AvatarBridge?.setPaused(${selectedTab != 0})", null)
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        webViewRef?.visibility = if (selectedTab == 0) View.VISIBLE else View.GONE
        webViewRef?.evaluateJavascript("window.AvatarBridge?.setPaused(${selectedTab != 0})", null)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun pushStateToAvatar(state: String) {
        agentState = state
        webViewRef?.evaluateJavascript("window.AvatarBridge?.setState(${JSONObject.quote(state)})", null)
    }

    fun pushEmotionToAvatar(emotion: String) {
        webViewRef?.evaluateJavascript("window.AvatarBridge?.setEmotion(${JSONObject.quote(emotion)})", null)
    }

    fun pushActionToAvatar(action: String) {
        if (action != "none") {
            webViewRef?.evaluateJavascript("window.AvatarBridge?.playAction(${JSONObject.quote(action)})", null)
        }
    }

    fun buildLiveSystemInstruction(): String {
        return "${selectedCharacter.systemPrompt}\n${selectedMode.personaInstruction}\n" +
            bondManager.buildBondPrompt(selectedCharacter.id) + "\n" +
            "Speak fluent, natural Bangladeshi Bengali (বাংলা) whenever the user speaks Bengali, and English if they speak English." +
            memoryStore.buildPromptBlock()
    }

    var voiceControllerRef by remember { mutableStateOf<VoiceAgentController?>(null) }

    fun submitPrompt(rawPrompt: String, speakReply: Boolean = true) {
        val prompt = macroManager.expandIfMatched(rawPrompt)
        messages.add(ChatMessage("user", rawPrompt))
        chatHistoryStore.saveAll(messages)
        pushEmotionToAvatar("thinking")
        pushStateToAvatar("thinking")

        // Check OfflineCommandBrain first for instant zero-API response
        val offlineReply = OfflineCommandBrain.tryHandleLocally(context, rawPrompt)
        if (offlineReply != null) {
            messages.add(ChatMessage("assistant", offlineReply.text, selectedCharacter.displayName, offlineReply.emotion))
            chatHistoryStore.saveAll(messages)
            pushEmotionToAvatar(offlineReply.emotion)
            pushActionToAvatar(offlineReply.action)
            if (speakReply) {
                pushStateToAvatar("speaking")
                voiceControllerRef?.speak(offlineReply.text, languageTag, selectedCharacter.ttsPitch, selectedCharacter.ttsRate)
            }
            return
        }

        val frameB64 = if (isVisionMode) captureTextureViewBase64(cameraTextureRef) else null

        scope.launch {
            val result = apiClient.sendMessage(
                context = context,
                memoryStore = memoryStore,
                config = config,
                character = selectedCharacter,
                mode = selectedMode,
                memoryBlock = memoryStore.buildPromptBlock(),
                bondPrompt = bondManager.buildBondPrompt(selectedCharacter.id),
                history = messages.toList(),
                userMessage = prompt,
                imageBase64 = frameB64
            )
            memories = memoryStore.getAll()
            debugLogs = DebugLogStore.getAll()

            result.onSuccess { reply ->
                bondLevel = bondManager.recordInteraction(selectedCharacter.id)
                activeQuiz = reply.quizCard
                activeNote = reply.noteCard
                messages.add(ChatMessage("assistant", reply.text, selectedCharacter.displayName, reply.emotion))
                chatHistoryStore.saveAll(messages)
                pushEmotionToAvatar(reply.emotion)
                pushActionToAvatar(reply.action)

                val usedNeural = if (!speakReply) false else if (config.elevenLabsKey.isNotBlank()) {
                    neuralTts.speakWithElevenLabs(
                        apiKey = config.elevenLabsKey,
                        text = reply.text,
                        onStart = { pushStateToAvatar("speaking") },
                        onDone = {
                            pushStateToAvatar("idle")
                            pushEmotionToAvatar("neutral")
                            if (isCallMode) {
                                scope.launch {
                                    delay(400)
                                    voiceControllerRef?.startListening(languageTag)
                                }
                            }
                        }
                    )
                } else {
                    neuralTts.speakFreeNatural(
                        text = reply.text,
                        languageTag = languageTag,
                        pitch = selectedCharacter.ttsPitch,
                        onStart = { pushStateToAvatar("speaking") },
                        onDone = {
                            pushStateToAvatar("idle")
                            pushEmotionToAvatar("neutral")
                            if (isCallMode) {
                                scope.launch {
                                    delay(400)
                                    voiceControllerRef?.startListening(languageTag)
                                }
                            }
                        }
                    )
                }

                if (speakReply && !usedNeural) {
                    pushStateToAvatar("speaking")
                    voiceControllerRef?.speak(reply.text, languageTag, selectedCharacter.ttsPitch, selectedCharacter.ttsRate)
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "নেটওয়ার্ক সমস্যা, আবার চেষ্টা করুন।"
                DebugLogStore.log("APIError", msg)
                debugLogs = DebugLogStore.getAll()
                messages.add(ChatMessage("assistant", msg, selectedCharacter.displayName, "sad"))
                chatHistoryStore.saveAll(messages)
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                pushEmotionToAvatar("sad")
                pushStateToAvatar("idle")
            }
        }
    }

    LaunchedEffect(sharedPrompt) {
        if (!sharedPrompt.isNullOrBlank() && isSetupDone && isUnlocked) {
            submitPrompt(sharedPrompt)
            onSharedPromptConsumed()
        }
    }

    val liveClient = remember {
        GeminiLiveClient(
            context = context,
            onStatusChanged = { st ->
                webViewRef?.post {
                    pushStateToAvatar(st)
                    isLiveConnected = (st != "idle")
                }
            },
            onTranscriptText = { txt ->
                webViewRef?.post {
                    messages.add(ChatMessage("assistant", txt, selectedCharacter.displayName, "happy"))
                    chatHistoryStore.saveAll(messages)
                }
            },
            onAudioLevel = { lvl ->
                webViewRef?.post {
                    webViewRef?.evaluateJavascript("window.AvatarBridge?.setAudioLevel($lvl)", null)
                }
            },
            onError = { err ->
                webViewRef?.post {
                    isLiveConnected = false
                    DebugLogStore.log("LiveAudio", err)
                    debugLogs = DebugLogStore.getAll()
                    Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                }
            }
        )
    }

    val voiceController = remember {
        VoiceAgentController(
            context = context,
            onListeningStateChanged = { listening ->
                if (listening) {
                    pushEmotionToAvatar("neutral")
                    pushStateToAvatar("listening")
                } else if (agentState == "listening") {
                    pushStateToAvatar("idle")
                }
            },
            onSpeechResult = { text -> submitPrompt(text) },
            onSpeechError = { err ->
                Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                pushStateToAvatar("idle")
                isCallMode = false
            },
            onSpeakingStateChanged = { speaking ->
                pushStateToAvatar(if (speaking) "speaking" else "idle")
                if (!speaking) {
                    pushEmotionToAvatar("neutral")
                    if (isCallMode) {
                        scope.launch {
                            delay(400)
                            voiceControllerRef?.startListening(languageTag)
                        }
                    }
                }
            }
        )
    }
    voiceControllerRef = voiceController

    val shakeDetector = remember {
        ShakeDetector(context) {
            if (isSetupDone && isUnlocked && agentState == "idle") {
                val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                if (hasPerm) voiceController.startListening(languageTag)
            }
        }
    }

    LaunchedEffect(isShakeEnabled) {
        if (isShakeEnabled) shakeDetector.start() else shakeDetector.stop()
    }

    DisposableEffect(Unit) {
        onDispose {
            shakeDetector.stop()
            voiceController.release()
            neuralTts.stop()
            liveClient.disconnect()
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            if (config.useLiveAudio && config.provider == AiProvider.GEMINI) {
                liveClient.connect(config.apiKey, config.modelName, buildLiveSystemInstruction())
            } else {
                voiceController.startListening(languageTag)
            }
        } else {
            Toast.makeText(context, "ভয়েস ব্যবহারের জন্য মাইক্রোফোন পারমিশন প্রয়োজন", Toast.LENGTH_SHORT).show()
        }
    }

    val videoCallPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { perms ->
        val camOk = perms[Manifest.permission.CAMERA] == true
        val micOk = perms[Manifest.permission.RECORD_AUDIO] == true
        if (camOk && micOk) {
            isVideoCallActive = true
            isVisionMode = true
            isCallMode = true
            voiceControllerRef?.startListening(languageTag)
        } else {
            Toast.makeText(context, "ভিডিও কলের জন্য ক্যামেরা ও মাইক্রোফোন পারমিশন দিন", Toast.LENGTH_SHORT).show()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            bgMode = "ar"
            webViewRef?.evaluateJavascript("window.AvatarBridge?.setBackgroundMode('ar')", null)
        } else {
            bgMode = "studio"
            isVisionMode = false
            webViewRef?.evaluateJavascript("window.AvatarBridge?.setBackgroundMode('studio')", null)
            Toast.makeText(context, "AR/ভিশন মোডের জন্য ক্যামেরা পারমিশন প্রয়োজন", Toast.LENGTH_SHORT).show()
        }
    }

    val docPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val extracted = DocumentReaderHelper.extractTextFromUri(context, uri)
            submitPrompt("এই ডকুমেন্টটি পড়ে বাংলায় সারসংক্ষেপ বলো:\n$extracted")
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val ok = BackupManager.exportJson(context, uri, memoryStore, chatHistoryStore, macroManager)
            Toast.makeText(context, if (ok) "ব্যাকআপ সেভ হয়েছে" else "ব্যাকআপ ব্যর্থ হয়েছে", Toast.LENGTH_SHORT).show()
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val ok = BackupManager.importJson(context, uri, memoryStore, chatHistoryStore, macroManager)
            if (ok) {
                memories = memoryStore.getAll()
                macros = macroManager.getAll()
                messages.clear()
                messages.addAll(chatHistoryStore.loadAll())
            }
            Toast.makeText(context, if (ok) "ব্যাকআপ রিস্টোর হয়েছে" else "রিস্টোর ব্যর্থ হয়েছে", Toast.LENGTH_SHORT).show()
        }
    }

    if (!packsReady) {
        ModelPacksScreen(
            packManager = packManager,
            onComplete = {
                packsReady = true
                packTick++
                prefs.edit().putBoolean("packs_setup_done", true).apply()
            }
        )
    } else if (!isSetupDone) {
        SetupWizardScreen(
            initialCharacter = selectedCharacter,
            initialMode = selectedMode,
            initialApiKey = config.apiKey,
            onComplete = { chosenChar, chosenMode, key, lang ->
                selectedCharacter = chosenChar
                selectedMode = chosenMode
                languageTag = lang
                config = config.copy(apiKey = key)
                securityManager.saveApiKey(key)
                prefs.edit()
                    .putBoolean("setup_done", true)
                    .putString("selected_character_id", chosenChar.id)
                    .putString("selected_mode_id", chosenMode.id)
                    .putString("lang_tag", lang)
                    .apply()
                isSetupDone = true
            }
        )
    } else if (!isUnlocked) {
        PinLockScreen(
            onVerify = { pin ->
                if (securityManager.verifyPin(pin)) {
                    isUnlocked = true
                    true
                } else false
            }
        )
    } else {
        // System back: subcategory handled in Settings; tabs go Home first.
        BackHandler(enabled = selectedTab != 0) { selectedTab = 0 }

        Scaffold(
            bottomBar = {
                NavigationBar(containerColor = Color(0xFF0F172A)) {
                    NavigationBarItem(selected = selectedTab == 0, onClick = { selectedTab = 0 }, icon = { Icon(Icons.Default.Home, contentDescription = "Home") }, label = { Text("Home") })
                    NavigationBarItem(selected = selectedTab == 1, onClick = { selectedTab = 1 }, icon = { Icon(Icons.Default.Chat, contentDescription = "Chat") }, label = { Text("Chat") })
                    NavigationBarItem(selected = selectedTab == 2, onClick = { selectedTab = 2 }, icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") }, label = { Text("Settings") })
                }
            }
        ) { padding ->
            Box(modifier = Modifier.padding(padding).fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(if (selectedTab == 0) 1f else 0f)
                        .alpha(if (selectedTab == 0) 1f else 0f)
                ) {
                    HomeAvatarScreen(
                        selectedCharacter = selectedCharacter,
                        agentState = agentState,
                        bgMode = bgMode,
                        isLiveAudioMode = config.useLiveAudio && config.provider == AiProvider.GEMINI,
                        isVideoCallActive = isVideoCallActive,
                        useFrontCamera = useFrontCamera,
                        onToggleVideoCall = {
                            if (isVideoCallActive) {
                                isVideoCallActive = false
                                isVisionMode = false
                                isCallMode = false
                                voiceController.stopListening()
                                voiceController.stopSpeaking()
                                neuralTts.stop()
                            } else {
                                val camOk = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                val micOk = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                if (camOk && micOk) {
                                    isVideoCallActive = true
                                    isVisionMode = true
                                    isCallMode = true
                                    voiceController.startListening(languageTag)
                                } else {
                                    videoCallPermLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
                                }
                            }
                        },
                        onFlipCamera = { useFrontCamera = !useFrontCamera },
                        onMicClick = {
                            neuralTts.stop()
                            if (config.useLiveAudio && config.provider == AiProvider.GEMINI) {
                                if (isLiveConnected) liveClient.disconnect()
                                else {
                                    val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                    if (hasPerm) liveClient.connect(config.apiKey, config.modelName, buildLiveSystemInstruction())
                                    else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            } else {
                                if (agentState == "listening") voiceController.stopListening()
                                else {
                                    voiceController.stopSpeaking()
                                    val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                    if (hasPerm) voiceController.startListening(languageTag)
                                    else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        onTextureViewReady = { tv -> cameraTextureRef = tv },
                        onCameraError = { msg -> Toast.makeText(context, msg, Toast.LENGTH_LONG).show() },
                        onWebViewReady = { webView -> webViewRef = webView },
                        onModelLoaded = { /* Ready */ },
                        onModelError = { err ->
                            DebugLogStore.log("WebView3D", err)
                            debugLogs = DebugLogStore.getAll()
                            Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                        }
                    )
                }

                when (selectedTab) {
                    1 -> Box(modifier = Modifier.fillMaxSize().zIndex(2f)) {
                        ChatSectionScreen(
                            selectedCharacter = selectedCharacter,
                            selectedMode = selectedMode,
                            messages = messages,
                            activeQuiz = activeQuiz,
                            activeNote = activeNote,
                            onDismissOverlay = { activeQuiz = null; activeNote = null },
                            onClearChat = { messages.clear(); chatHistoryStore.clear() },
                            onPickDocument = { docPickerLauncher.launch(arrayOf("application/pdf", "text/plain", "application/vnd.openxmlformats-officedocument.wordprocessingml.document")) },
                            onSendText = { text ->
                                // Chat tab = messaging: reply in text only, no voice playback.
                                neuralTts.stop()
                                voiceController.stopSpeaking()
                                submitPrompt(text, speakReply = false)
                            }
                        )
                    }
                    2 -> Box(modifier = Modifier.fillMaxSize().zIndex(2f).background(Color(0xFF070A12))) {
                        SettingsScreen(
                            selectedCharacter = selectedCharacter,
                            selectedMode = selectedMode,
                            bondLevel = bondLevel,
                            bgMode = bgMode,
                            languageTag = languageTag,
                            isCallMode = isCallMode,
                            isVisionMode = isVisionMode,
                            isShakeEnabled = isShakeEnabled,
                            isFloatingEnabled = isFloatingEnabled,
                            macros = macros,
                            debugLogs = debugLogs,
                            config = config,
                            pinEnabled = securityManager.isPinEnabled(),
                            downloadedPackIds = remember(packTick) {
                                packManager.downloadedCharacters().map { it.id }.toSet()
                            },
                            packProgress = packProgress,
                            onDownloadPack = { charItem ->
                                scope.launch(Dispatchers.IO) {
                                    val ok = packManager.download(charItem) { p ->
                                        packProgress = packProgress + (charItem.id to p)
                                    }
                                    withContext(Dispatchers.Main) {
                                        packProgress = packProgress - charItem.id
                                        packTick++
                                        Toast.makeText(
                                            context,
                                            if (ok) "${charItem.displayName} pack download সম্পূর্ণ" else "${charItem.displayName} download ব্যর্থ — আবার চেষ্টা করুন",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            },
                            onDeletePack = { charItem ->
                                packManager.delete(charItem)
                                if (selectedCharacter.id == charItem.id) {
                                    val fallback = AvatarCatalog.characters.first()
                                    selectedCharacter = fallback
                                    prefs.edit().putString("selected_character_id", fallback.id).apply()
                                    webViewRef?.evaluateJavascript(
                                        "window.AvatarBridge?.loadModel(${JSONObject.quote(fallback.assetPath)}, ${JSONObject.quote(fallback.displayName)})",
                                        null
                                    )
                                }
                                packTick++
                                Toast.makeText(context, "${charItem.displayName} pack মোছা হয়েছে", Toast.LENGTH_SHORT).show()
                            },
                            onSelectCharacter = { charItem ->
                                if (!packManager.isDownloaded(charItem)) {
                                    Toast.makeText(context, "${charItem.displayName} এখনো download হয়নি — নিচের Character Packs থেকে download করুন", Toast.LENGTH_LONG).show()
                                    return@SettingsScreen
                                }
                                selectedCharacter = charItem
                                bondLevel = bondManager.getLevel(charItem.id)
                                prefs.edit().putString("selected_character_id", charItem.id).apply()
                                voiceController.stopSpeaking(); neuralTts.stop(); liveClient.disconnect()
                                webViewRef?.evaluateJavascript("window.AvatarBridge?.loadModel(${JSONObject.quote(charItem.assetPath)}, ${JSONObject.quote(charItem.displayName)})", null)
                                Toast.makeText(context, "${charItem.displayName} সিলেক্ট করা হয়েছে", Toast.LENGTH_SHORT).show()
                            },
                            onSelectMode = { mode ->
                                selectedMode = mode
                                prefs.edit().putString("selected_mode_id", mode.id).apply()
                                Toast.makeText(context, "${mode.labelBn} চালু হয়েছে", Toast.LENGTH_SHORT).show()
                            },
                            onSelectBgMode = { mode ->
                                if (mode == "ar") {
                                    val hasCam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                    if (hasCam) { bgMode = "ar"; webViewRef?.evaluateJavascript("window.AvatarBridge?.setBackgroundMode('ar')", null) }
                                    else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                } else {
                                    bgMode = mode; isVisionMode = false
                                    webViewRef?.evaluateJavascript("window.AvatarBridge?.setBackgroundMode(${JSONObject.quote(mode)})", null)
                                }
                            },
                            onSelectLanguage = { tag ->
                                languageTag = tag
                                prefs.edit().putString("lang_tag", tag).apply()
                            },
                            onToggleCallMode = { enabled ->
                                isCallMode = enabled
                                if (!enabled) voiceController.stopListening()
                            },
                            onToggleVisionMode = { enabled ->
                                if (enabled) {
                                    val hasCam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                    if (hasCam) { isVisionMode = true; bgMode = "ar"; webViewRef?.evaluateJavascript("window.AvatarBridge?.setBackgroundMode('ar')", null) }
                                    else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                } else isVisionMode = false
                            },
                            onToggleShake = { enabled ->
                                isShakeEnabled = enabled
                                prefs.edit().putBoolean("shake_enabled", enabled).apply()
                            },
                            onToggleFloating = { enabled ->
                                if (enabled) {
                                    if (Settings.canDrawOverlays(context)) {
                                        isFloatingEnabled = true
                                        context.startService(Intent(context, FloatingAvatarService::class.java))
                                    } else {
                                        context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
                                    }
                                } else {
                                    isFloatingEnabled = false
                                    context.stopService(Intent(context, FloatingAvatarService::class.java))
                                }
                            },
                            memories = memories,
                            onAddMemory = { fact -> memoryStore.addMemory(fact); memories = memoryStore.getAll() },
                            onDeleteMemory = { idx -> memoryStore.deleteAt(idx); memories = memoryStore.getAll() },
                            onGenerateMoodJournal = {
                                selectedTab = 1
                                submitPrompt("আমাদের আজকের কথাবার্তা বিশ্লেষণ করে আমার মুড কেমন ছিল এবং একটি ছোট পারসোনাল পরামর্শ বাংলায় বলো।")
                            },
                            onAddMacro = { t, i -> macroManager.addMacro(t, i); macros = macroManager.getAll() },
                            onDeleteMacro = { idx -> macroManager.deleteAt(idx); macros = macroManager.getAll() },
                            onClearLogs = { DebugLogStore.clear(); debugLogs = emptyList() },
                            onExportBackup = { exportBackupLauncher.launch("jemi_backup.json") },
                            onImportBackup = { importBackupLauncher.launch(arrayOf("application/json")) },
                            onPlayAction = { act -> pushActionToAvatar(act); Toast.makeText(context, "অঙ্গভঙ্গি: $act", Toast.LENGTH_SHORT).show() },
                            onResetCamera = { webViewRef?.evaluateJavascript("window.AvatarBridge?.resetCamera()", null) },
                            onTogglePin = { enabled, newPin ->
                                if (enabled && newPin.length == 4) { securityManager.setPin(newPin); Toast.makeText(context, "PIN লক চালু হয়েছে", Toast.LENGTH_SHORT).show() }
                                else if (!enabled) { securityManager.setPinEnabled(false); Toast.makeText(context, "PIN লক বন্ধ করা হয়েছে", Toast.LENGTH_SHORT).show() }
                            },
                            onTestApiKey = { testCfg ->
                                scope.launch {
                                    apiClient.testApiKey(testCfg)
                                        .onSuccess { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
                                        .onFailure { Toast.makeText(context, it.localizedMessage ?: "API Test failed", Toast.LENGTH_LONG).show() }
                                }
                            },
                            onSaveConfig = { updated ->
                                config = updated
                                securityManager.saveApiKey(updated.apiKey)
                                securityManager.saveElevenLabsKey(updated.elevenLabsKey)
                                prefs.edit()
                                    .putString("provider", updated.provider.name)
                                    .putString("model_name", updated.modelName)
                                    .putString("base_url", updated.baseUrl)
                                    .putString("webhook_url", updated.webhookUrl)
                                    .putBoolean("enable_web_search", updated.enableWebSearch)
                                    .putBoolean("use_live_audio", updated.useLiveAudio)
                                    .putBoolean("enable_daily_checkin", updated.enableDailyCheckIn)
                                    .apply()
                                Toast.makeText(context, "Settings saved securely", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            }
        }
    }

    AnimatedVisibility(visible = showSplash, exit = fadeOut()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF050811))
                .zIndex(10f),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.splash_character),
                    contentDescription = "Jemi Character",
                    modifier = Modifier
                        .size(160.dp)
                        .clip(CircleShape)
                        .border(3.dp, Color(0xFF38BDF8), CircleShape)
                )
                Text("Jemi", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = Color.White)
                Text("Personal 3D AI Agent", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF38BDF8))
                CircularProgressIndicator(color = Color(0xFF38BDF8), modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
            }
        }
    }
}
