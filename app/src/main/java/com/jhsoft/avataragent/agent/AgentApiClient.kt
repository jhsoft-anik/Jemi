package com.jhsoft.avataragent.agent

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

enum class AiProvider { GEMINI, OPENAI_COMPATIBLE }

data class AgentConfig(
    val provider: AiProvider = AiProvider.GEMINI,
    val apiKey: String = "",
    val elevenLabsKey: String = "",
    val webhookUrl: String = "",
    val modelName: String = "gemini-2.5-flash",
    val baseUrl: String = "https://generativelanguage.googleapis.com",
    val enableWebSearch: Boolean = false,
    val useLiveAudio: Boolean = false,
    val enableDailyCheckIn: Boolean = false
)

data class ChatMessage(
    val role: String,
    val text: String,
    val characterName: String = "",
    val emotion: String = "neutral"
)

data class QuizCardData(
    val question: String,
    val options: List<String>,
    val correctIndex: Int
)

data class NoteCardData(
    val title: String,
    val body: String
)

data class AgentReply(
    val text: String,
    val emotion: String,
    val action: String = "none",
    val taskCommand: String? = null,
    val newMemory: String? = null,
    val quizCard: QuizCardData? = null,
    val noteCard: NoteCardData? = null
)

class AgentApiClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private fun buildSystemPrompt(
        character: AvatarCharacter,
        mode: CompanionMode,
        memoryBlock: String,
        bondPrompt: String,
        webhookUrl: String
    ): String {
        val teacherExtra = if (mode == CompanionMode.TEACHER) {
            "\n5. In Teacher Mode, when explaining a concept or testing the user, you may include [NOTE:Short Title|2-line summary] or [QUIZ:Question|Option1|Option2|Option3|0]."
        } else ""
        val webhookNote = if (webhookUrl.isNotBlank()) "\nDefault Webhook/Bridge URL: $webhookUrl" else ""

        return """
            ${character.systemPrompt}
            Current Personality Mode (${mode.labelEn}): ${mode.personaInstruction}
            $bondPrompt
            $memoryBlock$webhookNote

            LANGUAGE & AGENTIC RULES:
            - Speak fluent, natural, warm Bangladeshi Bengali (বাংলা) whenever the user writes or speaks in Bengali, Banglish, or asks in Bengali. Speak fluent English if the user speaks in English.
            - You have real tools (`web_search`, `fetch_webpage`, `call_webhook`, `read_notifications`, `run_device_action`, `save_memory`). Use them proactively whenever the user asks for live web info, website reading, notifications, opening apps, or device control!

            RESPONSE TAG RULES (place only at the very start of your final spoken reply):
            1. ALWAYS start with one mood tag: [MOOD:neutral], [MOOD:happy], [MOOD:sad], [MOOD:angry], [MOOD:surprised], or [MOOD:thinking].
            2. Whenever asked for a gesture, add ONE tag: [ACTION:wave] (হাই/হ্যালো), [ACTION:bye] (বিদায়/টাটা/আজ আর কথা না), [ACTION:salute] (কোনো কাজ দেওয়া বা সম্পন্ন হলে), [ACTION:laugh] (মজার কথা/হাসো বললে), [ACTION:dance] (নাচো), [ACTION:bow] (সালাম/নমস্কার), or [ACTION:nod] (মাথা নাড়াও).$teacherExtra
        """.trimIndent()
    }

    private fun detectRequestedAction(userMessage: String): String {
        val m = userMessage.lowercase()
        return when {
            m.contains("টাটা") || m.contains("বাই বাই") || m.contains("আর কথা না") || m.contains("আজকের মতো") || m.contains("bye") || m.contains("tata") -> "bye"
            m.contains("হাসো") || m.contains("হাসাও") || m.contains("laugh") || m.contains("মজা করো") -> "laugh"
            m.contains("সেলুট") || m.contains("salute") -> "salute"
            m.contains("হাই") || m.contains("হ্যালো") || m.contains("hello") || m.contains("wave") -> "wave"
            m.contains("নাচ") || m.contains("dance") -> "dance"
            m.contains("সালাম") || m.contains("নমস্কার") || m.contains("bow") -> "bow"
            m.contains("মাথা") || m.contains("nod") || m.contains("হ্যাঁ বল") -> "nod"
            // Any concrete task request gets a salute acknowledgement.
            m.contains("কাজ করো") || m.contains("কাজটা") || m.contains("করে দাও") || m.contains("খুলে দাও") ||
                m.contains("চালু করো") || m.contains("বাজাও") || m.contains("সার্চ করো") || m.contains("search") ||
                m.contains("পড়ে শোনাও") || m.contains("ফোন করো") || m.contains("ডায়াল") ||
                m.startsWith("open ") || m.contains(" খোলো") -> "salute"
            else -> "none"
        }
    }

    private fun parseTagsAndText(rawText: String, userMessage: String): AgentReply {
        var text = rawText.trim()

        val moodRegex = Regex("\\[MOOD:(neutral|happy|sad|angry|surprised|thinking)\\]", RegexOption.IGNORE_CASE)
        val emotion = moodRegex.find(text)?.groupValues?.getOrNull(1)?.lowercase() ?: "neutral"
        text = text.replace(moodRegex, "")

        val actionRegex = Regex("\\[ACTION:(wave|dance|bow|nod|bye|salute|laugh)\\]", RegexOption.IGNORE_CASE)
        val parsedAction = actionRegex.find(text)?.groupValues?.getOrNull(1)?.lowercase() ?: "none"
        text = text.replace(actionRegex, "")
        val finalAction = if (parsedAction != "none") parsedAction else detectRequestedAction(userMessage)

        var quizCard: QuizCardData? = null
        val quizRegex = Regex("\\[QUIZ:([^\\]]+)\\]", RegexOption.IGNORE_CASE)
        val quizRaw = quizRegex.find(text)?.groupValues?.getOrNull(1)
        if (!quizRaw.isNullOrBlank()) {
            val parts = quizRaw.split("|").map { it.trim() }
            if (parts.size >= 5) {
                quizCard = QuizCardData(
                    question = parts[0],
                    options = parts.subList(1, 4),
                    correctIndex = parts[4].toIntOrNull()?.coerceIn(0, 2) ?: 0
                )
            }
            text = text.replace(quizRegex, "")
        }

        var noteCard: NoteCardData? = null
        val noteRegex = Regex("\\[NOTE:([^\\]]+)\\]", RegexOption.IGNORE_CASE)
        val noteRaw = noteRegex.find(text)?.groupValues?.getOrNull(1)
        if (!noteRaw.isNullOrBlank()) {
            val parts = noteRaw.split("|").map { it.trim() }
            if (parts.size >= 2) {
                noteCard = NoteCardData(title = parts[0], body = parts[1])
            }
            text = text.replace(noteRegex, "")
        }

        return AgentReply(
            text = text.trim().ifBlank { "হয়েছে!" },
            emotion = emotion,
            action = finalAction,
            quizCard = quizCard,
            noteCard = noteCard
        )
    }

    suspend fun testApiKey(config: AgentConfig): Result<String> = withContext(Dispatchers.IO) {
        if (config.apiKey.isBlank()) return@withContext Result.failure(IllegalArgumentException("API Key খালি আছে।"))
        try {
            if (config.provider == AiProvider.GEMINI) {
                val cleanBase = config.baseUrl.trimEnd('/')
                val url = "$cleanBase/v1beta/models/${config.modelName}:generateContent?key=${config.apiKey.trim()}"
                val body = JSONObject().apply {
                    put("contents", JSONArray().put(JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().put(JSONObject().put("text", "Say OK in 1 word")))
                    }))
                }
                val req = Request.Builder().url(url).post(body.toString().toRequestBody(jsonMedia)).build()
                client.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) Result.success("API Key সঠিকভাবে কাজ করছে!")
                    else Result.failure(IllegalStateException("HTTP ${resp.code}: ${extractGeminiError(raw)}"))
                }
            } else {
                Result.success("OpenAI-compatible কনফিগারেশন সেভ হয়েছে।")
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        context: Context,
        memoryStore: MemoryStore,
        config: AgentConfig,
        character: AvatarCharacter,
        mode: CompanionMode,
        memoryBlock: String,
        bondPrompt: String,
        history: List<ChatMessage>,
        userMessage: String,
        imageBase64: String? = null
    ): Result<AgentReply> = withContext(Dispatchers.IO) {
        if (config.apiKey.isBlank()) {
            val demoAction = detectRequestedAction(userMessage)
            val demoText = when (mode) {
                CompanionMode.GIRLFRIEND -> "হাই! Settings-এ গিয়ে তোমার Gemini API Key দাও, তাহলে আমরা বাংলায় কথা বলতে পারব।"
                CompanionMode.TEACHER -> "স্বাগতম! Settings-এ Gemini API Key দিলে যেকোনো বিষয়ে বাংলায় বুঝিয়ে দেব।"
                CompanionMode.FRIEND -> "এই তো বন্ধু! Settings-এ Gemini API Key বসাও, তারপর জমিয়ে বাংলায় আড্ডা দেব।"
                CompanionMode.ASSISTANT -> "হ্যালো! আমি ${character.displayName}। Settings-এ Gemini API Key দিলে সাহায্য করতে পারব।"
            }
            return@withContext Result.success(
                AgentReply(text = demoText, emotion = "happy", action = demoAction)
            )
        }

        try {
            when (config.provider) {
                AiProvider.GEMINI -> callGeminiAgentLoop(
                    context, memoryStore, config, character, mode, memoryBlock, bondPrompt, history, userMessage, imageBase64
                )
                AiProvider.OPENAI_COMPATIBLE -> callOpenAiCompatible(
                    config, character, mode, memoryBlock, bondPrompt, history, userMessage
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun callGeminiAgentLoop(
        context: Context,
        memoryStore: MemoryStore,
        config: AgentConfig,
        character: AvatarCharacter,
        mode: CompanionMode,
        memoryBlock: String,
        bondPrompt: String,
        history: List<ChatMessage>,
        userMessage: String,
        imageBase64: String?
    ): Result<AgentReply> {
        val model = config.modelName.trim()
        val firstTry = runGeminiLoopWithModel(
            context, memoryStore, config, model, character, mode, memoryBlock, bondPrompt, history, userMessage, imageBase64
        )
        if (firstTry.isSuccess) return firstTry

        val fallbackModel = if (model == "gemini-2.0-flash") "gemini-2.5-flash" else "gemini-2.0-flash"
        return runGeminiLoopWithModel(
            context, memoryStore, config, fallbackModel, character, mode, memoryBlock, bondPrompt, history, userMessage, imageBase64
        )
    }

    private fun runGeminiLoopWithModel(
        context: Context,
        memoryStore: MemoryStore,
        config: AgentConfig,
        model: String,
        character: AvatarCharacter,
        mode: CompanionMode,
        memoryBlock: String,
        bondPrompt: String,
        history: List<ChatMessage>,
        userMessage: String,
        imageBase64: String?
    ): Result<AgentReply> {
        val cleanBase = config.baseUrl.trimEnd('/')
        val url = "$cleanBase/v1beta/models/$model:generateContent?key=${config.apiKey.trim()}"

        val contents = JSONArray()
        history.takeLast(10).forEach { msg ->
            contents.put(JSONObject().apply {
                put("role", if (msg.role == "user") "user" else "model")
                put("parts", JSONArray().put(JSONObject().put("text", msg.text)))
            })
        }

        val currentParts = JSONArray().apply {
            put(JSONObject().put("text", userMessage))
            if (!imageBase64.isNullOrBlank()) {
                put(JSONObject().apply {
                    put("inlineData", JSONObject().apply {
                        put("mimeType", "image/jpeg")
                        put("data", imageBase64)
                    })
                })
            }
        }
        contents.put(JSONObject().apply {
            put("role", "user")
            put("parts", currentParts)
        })

        val toolsArray = JSONArray().apply {
            put(JSONObject().put("functionDeclarations", AgentTools.getFunctionDeclarationsJson()))
        }

        // Up to 4 multi-step tool calling iterations
        for (step in 0 until 4) {
            val bodyJson = JSONObject().apply {
                put("systemInstruction", JSONObject().apply {
                    put("parts", JSONArray().put(JSONObject().put("text",
                        buildSystemPrompt(character, mode, memoryBlock, bondPrompt, config.webhookUrl))))
                })
                put("contents", contents)
                put("tools", toolsArray)
            }

            val req = Request.Builder().url(url).post(bodyJson.toString().toRequestBody(jsonMedia)).build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return Result.failure(IllegalStateException("Gemini (${resp.code}): ${extractGeminiError(raw)}"))
                }
                val parsed = JSONObject(raw)
                val modelContent = parsed.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?: return Result.failure(IllegalStateException("Empty Gemini response"))

                val parts = modelContent.optJSONArray("parts") ?: JSONArray()
                val functionCalls = mutableListOf<Pair<String, JSONObject>>()
                val textBuilder = StringBuilder()

                for (i in 0 until parts.length()) {
                    val part = parts.optJSONObject(i) ?: continue
                    val fc = part.optJSONObject("functionCall")
                    if (fc != null) {
                        functionCalls.add(fc.optString("name") to (fc.optJSONObject("args") ?: JSONObject()))
                    } else {
                        val t = part.optString("text")
                        if (t.isNotBlank()) textBuilder.append(t)
                    }
                }

                if (functionCalls.isEmpty()) {
                    return Result.success(parseTagsAndText(textBuilder.toString(), userMessage))
                }

                // Append model's functionCall turn and execute tools
                contents.put(modelContent)
                val responseParts = JSONArray()
                for ((fnName, fnArgs) in functionCalls) {
                    val toolOut = AgentTools.executeTool(context, memoryStore, config.webhookUrl, fnName, fnArgs)
                    responseParts.put(JSONObject().apply {
                        put("functionResponse", JSONObject().apply {
                            put("name", fnName)
                            put("response", JSONObject().put("result", toolOut))
                        })
                    })
                }
                contents.put(JSONObject().apply {
                    put("role", "user")
                    put("parts", responseParts)
                })
            }
        }

        return Result.success(parseTagsAndText("[MOOD:happy] কাজটি সম্পন্ন হয়েছে!", userMessage))
    }

    private fun extractGeminiError(raw: String): String {
        return try {
            JSONObject(raw).optJSONObject("error")?.optString("message").orEmpty().ifBlank { raw.take(160) }
        } catch (_: Exception) {
            raw.take(160)
        }
    }

    private fun callOpenAiCompatible(
        config: AgentConfig,
        character: AvatarCharacter,
        mode: CompanionMode,
        memoryBlock: String,
        bondPrompt: String,
        history: List<ChatMessage>,
        userMessage: String
    ): Result<AgentReply> {
        val cleanBase = config.baseUrl.trimEnd('/')
        val url = if (cleanBase.endsWith("/v1")) "$cleanBase/chat/completions" else "$cleanBase/v1/chat/completions"

        val messages = JSONArray().apply {
            put(JSONObject().apply {
                put("role", "system")
                put("content", buildSystemPrompt(character, mode, memoryBlock, bondPrompt, config.webhookUrl))
            })
            history.takeLast(10).forEach { msg ->
                put(JSONObject().apply {
                    put("role", msg.role)
                    put("content", msg.text)
                })
            }
            put(JSONObject().apply {
                put("role", "user")
                put("content", userMessage)
            })
        }

        val bodyJson = JSONObject().apply {
            put("model", config.modelName)
            put("messages", messages)
        }

        val req = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer ${config.apiKey.trim()}")
            .post(bodyJson.toString().toRequestBody(jsonMedia))
            .build()

        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                return Result.failure(IllegalStateException("API (${resp.code}): ${raw.take(160)}"))
            }
            val parsed = JSONObject(raw)
            val text = parsed.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content")
                .orEmpty()
            return Result.success(parseTagsAndText(text, userMessage))
        }
    }
}
