package com.jhsoft.avataragent.voice

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

class NeuralTtsPlayer(private val context: Context) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private var mediaPlayer: MediaPlayer? = null
    @Volatile private var cancelled = false

    /**
     * 100% Free natural voice without any API key using chunked TTS MP3 playback.
     */
    suspend fun speakFreeNatural(
        text: String,
        languageTag: String = "bn-BD",
        pitch: Float = 1.0f,
        onStart: () -> Unit,
        onDone: () -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        val clean = text
            .replace(Regex("[*_`#~\\[\\]]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (clean.isBlank()) return@withContext false

        cancelled = false
        val hasBengali = clean.any { it in '\u0980'..'\u09FF' }
        val tl = if (hasBengali) "bn" else if (languageTag.startsWith("bn")) "bn" else "en"
        val chunks = splitIntoChunks(clean, 170)

        try {
            var started = false
            for (chunk in chunks) {
                if (cancelled) break
                val url = "https://translate.google.com/translate_tts?ie=UTF-8&tl=$tl&client=tw-ob&q=" + Uri.encode(chunk)
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
                    .build()

                val bytes = client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) null else resp.body?.bytes()
                } ?: return@withContext false

                val tempFile = File(context.cacheDir, "jiva_free_tts.mp3")
                tempFile.writeBytes(bytes)

                val ok = playFileSuspending(tempFile.absolutePath, pitch) {
                    if (!started) {
                        started = true
                        onStart()
                    }
                }
                if (!ok) return@withContext false
            }
            withContext(Dispatchers.Main) { onDone() }
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun speakWithElevenLabs(
        apiKey: String,
        text: String,
        voiceId: String = "EXAVITQu4vr4xnSDxMaL",
        onStart: () -> Unit,
        onDone: () -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || text.isBlank()) return@withContext false
        cancelled = false
        try {
            val url = "https://api.elevenlabs.io/v1/text-to-speech/$voiceId"
            val body = JSONObject().apply {
                put("text", text)
                put("model_id", "eleven_multilingual_v2")
            }.toString().toRequestBody("application/json; charset=utf-8".toMediaType())

            val req = Request.Builder()
                .url(url)
                .addHeader("xi-api-key", apiKey)
                .addHeader("Accept", "audio/mpeg")
                .post(body)
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext false
                val bytes = resp.body?.bytes() ?: return@withContext false
                val tempFile = File(context.cacheDir, "jiva_tts.mp3")
                tempFile.writeBytes(bytes)
                playFileSuspending(tempFile.absolutePath, 1.0f, onStart)
                withContext(Dispatchers.Main) { onDone() }
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun playFileSuspending(path: String, pitch: Float, onPreparedCallback: () -> Unit): Boolean =
        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                try {
                    mediaPlayer?.release()
                    mediaPlayer = MediaPlayer().apply {
                        setDataSource(path)
                        setOnPreparedListener { mp ->
                            try {
                                mp.playbackParams = mp.playbackParams.setPitch(pitch.coerceIn(0.75f, 1.35f))
                            } catch (_: Exception) {}
                            onPreparedCallback()
                            mp.start()
                        }
                        setOnCompletionListener {
                            if (cont.isActive) cont.resume(true)
                        }
                        setOnErrorListener { _, _, _ ->
                            if (cont.isActive) cont.resume(false)
                            true
                        }
                        prepareAsync()
                    }
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(false)
                }
            }
        }

    private fun splitIntoChunks(text: String, maxLen: Int): List<String> {
        val result = mutableListOf<String>()
        var remaining = text
        while (remaining.length > maxLen) {
            var cut = remaining.lastIndexOfAny(charArrayOf('।', '.', '?', '!', ',', ' '), maxLen)
            if (cut <= 0) cut = maxLen
            result.add(remaining.substring(0, cut + 1).trim())
            remaining = remaining.substring(cut + 1).trim()
        }
        if (remaining.isNotBlank()) result.add(remaining)
        return result
    }

    fun stop() {
        cancelled = true
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        } catch (_: Exception) {}
        mediaPlayer = null
    }
}
