package com.jhsoft.avataragent.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.util.Base64
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.sqrt

class GeminiLiveClient(
    private val context: Context,
    private val onStatusChanged: (String) -> Unit,
    private val onTranscriptText: (String) -> Unit,
    private val onAudioLevel: (Float) -> Unit,
    private val onError: (String) -> Unit
) {
    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private var webSocket: WebSocket? = null
    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    @Volatile private var isStreaming = false
    private var recordThread: Thread? = null

    fun connect(apiKey: String, modelName: String, systemPrompt: String) {
        if (apiKey.isBlank()) {
            onError("Gemini Live Audio চালু করতে Settings-এ API Key দিন।")
            return
        }
        disconnect()

        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        audioManager?.mode = AudioManager.MODE_IN_COMMUNICATION

        val cleanModel = if (modelName.startsWith("models/")) modelName else "models/$modelName"
        val url = "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=$apiKey"
        val request = Request.Builder().url(url).build()

        initAudioTrack()
        onStatusChanged("connecting")

        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: Response) {
                val setup = JSONObject().apply {
                    put("setup", JSONObject().apply {
                        put("model", cleanModel)
                        put("generationConfig", JSONObject().apply {
                            put("responseModalities", JSONArray().put("AUDIO"))
                        })
                        put("systemInstruction", JSONObject().apply {
                            put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
                        })
                    })
                }
                ws.send(setup.toString())
                onStatusChanged("listening")
                startMicStreaming(ws)
            }

            override fun onMessage(ws: WebSocket, text: String) {
                try {
                    val json = JSONObject(text)
                    val serverContent = json.optJSONObject("serverContent") ?: return
                    if (serverContent.optBoolean("turnComplete", false)) {
                        onAudioLevel(0f)
                        onStatusChanged("listening")
                    }
                    val modelTurn = serverContent.optJSONObject("modelTurn") ?: return
                    val parts = modelTurn.optJSONArray("parts") ?: return
                    for (i in 0 until parts.length()) {
                        val part = parts.optJSONObject(i) ?: continue
                        val partText = part.optString("text")
                        if (partText.isNotBlank()) onTranscriptText(partText)

                        val inlineData = part.optJSONObject("inlineData")
                        val b64 = inlineData?.optString("data").orEmpty()
                        if (b64.isNotBlank()) {
                            val pcm = Base64.decode(b64, Base64.DEFAULT)
                            playPcmChunk(pcm)
                        }
                    }
                } catch (_: Exception) { }
            }

            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                onStatusChanged("idle")
                onError("Live Audio সংযোগ বিচ্ছিন্ন: ${t.localizedMessage ?: "Network error"}")
                stopMicStreaming()
            }

            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                onStatusChanged("idle")
                stopMicStreaming()
            }
        })
    }

    private fun initAudioTrack() {
        val minBuf = AudioTrack.getMinBufferSize(
            24000,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(24000)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        audioTrack?.play()
    }

    private fun playPcmChunk(pcm: ByteArray) {
        onStatusChanged("speaking")
        val rms = computeRms(pcm, pcm.size)
        onAudioLevel((rms * 4.5f).coerceIn(0.15f, 1.0f))
        audioTrack?.write(pcm, 0, pcm.size)
    }

    @SuppressLint("MissingPermission")
    private fun startMicStreaming(ws: WebSocket) {
        val sampleRate = 16000
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        audioRecord = AudioRecord(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf * 2
        )

        if (audioRecord?.state != AudioRecord.STATE_INITIALIZED) {
            onError("মাইক্রোফোন চালু করা যায়নি।")
            return
        }

        if (AcousticEchoCanceler.isAvailable()) {
            echoCanceler = AcousticEchoCanceler.create(audioRecord!!.audioSessionId)?.apply {
                enabled = true
            }
        }

        isStreaming = true
        audioRecord?.startRecording()

        recordThread = Thread {
            val buffer = ByteArray(2048)
            while (isStreaming) {
                val read = audioRecord?.read(buffer, 0, buffer.size) ?: -1
                if (read > 0) {
                    val b64 = Base64.encodeToString(buffer, 0, read, Base64.NO_WRAP)
                    val payload = JSONObject().apply {
                        put("realtimeInput", JSONObject().apply {
                            put("mediaChunks", JSONArray().put(JSONObject().apply {
                                put("mimeType", "audio/pcm;rate=16000")
                                put("data", b64)
                            }))
                        })
                    }
                    ws.send(payload.toString())
                }
            }
        }.apply { start() }
    }

    private fun computeRms(pcm: ByteArray, length: Int): Float {
        var sum = 0.0
        var count = 0
        var i = 0
        while (i + 1 < length) {
            val sample = ((pcm[i + 1].toInt() shl 8) or (pcm[i].toInt() and 0xFF)).toShort()
            val norm = sample / 32768.0
            sum += norm * norm
            count++
            i += 2
        }
        return if (count > 0) sqrt(sum / count).toFloat() else 0f
    }

    private fun stopMicStreaming() {
        isStreaming = false
        try { recordThread?.join(300) } catch (_: Exception) {}
        recordThread = null
        try { echoCanceler?.release() } catch (_: Exception) {}
        echoCanceler = null
        try {
            audioRecord?.stop()
            audioRecord?.release()
        } catch (_: Exception) {}
        audioRecord = null
    }

    fun disconnect() {
        stopMicStreaming()
        try { webSocket?.close(1000, "User stopped") } catch (_: Exception) {}
        webSocket = null
        try {
            audioTrack?.stop()
            audioTrack?.release()
        } catch (_: Exception) {}
        audioTrack = null
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        audioManager?.mode = AudioManager.MODE_NORMAL
        onAudioLevel(0f)
        onStatusChanged("idle")
    }
}
