package com.jhsoft.avataragent.voice

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.Locale
import java.util.UUID

class VoiceAgentController(
    private val context: Context,
    private val onListeningStateChanged: (Boolean) -> Unit,
    private val onSpeechResult: (String) -> Unit,
    private val onSpeechError: (String) -> Unit,
    private val onSpeakingStateChanged: (Boolean) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    @Volatile private var ttsReady = false

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                tts?.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        mainHandler.post { onSpeakingStateChanged(true) }
                    }

                    override fun onDone(utteranceId: String?) {
                        mainHandler.post { onSpeakingStateChanged(false) }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        mainHandler.post { onSpeakingStateChanged(false) }
                    }
                })
            }
        }
    }

    fun startListening(languageTag: String = "bn-BD") {
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                onSpeechError("এই ডিভাইসে Speech Recognition সার্ভিস পাওয়া যায়নি।")
                return@post
            }

            speechRecognizer?.destroy()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) { onListeningStateChanged(true) }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() { onListeningStateChanged(false) }
                    override fun onError(error: Int) {
                        onListeningStateChanged(false)
                        onSpeechError("ভয়েস শোনা যায়নি (code $error), আবার বলুন।")
                    }
                    override fun onResults(results: Bundle?) {
                        onListeningStateChanged(false)
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = matches?.firstOrNull().orEmpty().trim()
                        if (text.isNotEmpty()) onSpeechResult(text)
                        else onSpeechError("কোনো কথা শনাক্ত হয়নি।")
                    }
                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            }
            speechRecognizer?.startListening(intent)
        }
    }

    fun stopListening() {
        mainHandler.post {
            speechRecognizer?.stopListening()
            onListeningStateChanged(false)
        }
    }

    fun speak(text: String, languageTag: String = "bn-BD", pitch: Float = 1.05f, rate: Float = 1.0f) {
        val engine = tts
        if (!ttsReady || engine == null || text.isBlank()) {
            mainHandler.post { onSpeakingStateChanged(false) }
            return
        }

        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        audioManager?.mode = AudioManager.MODE_NORMAL

        val cleanText = text
            .replace(Regex("[*_`#~\\[\\]]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleanText.isBlank()) {
            mainHandler.post { onSpeakingStateChanged(false) }
            return
        }

        val hasBengali = cleanText.any { it in '\u0980'..'\u09FF' }
        if (hasBengali) {
            val bnVoices = engine.voices?.filter { it.locale.language == "bn" }
                ?.sortedByDescending { it.quality }
                .orEmpty()
            val preferredBn = bnVoices.firstOrNull { it.locale.country == "BD" && it.quality >= Voice.QUALITY_HIGH }
                ?: bnVoices.firstOrNull { it.locale.country == "BD" }
                ?: bnVoices.firstOrNull()
            if (preferredBn != null) {
                engine.voice = preferredBn
            } else {
                val resBd = engine.setLanguage(Locale("bn", "BD"))
                if (resBd < TextToSpeech.LANG_AVAILABLE) {
                    val resIn = engine.setLanguage(Locale("bn", "IN"))
                    if (resIn < TextToSpeech.LANG_AVAILABLE) {
                        engine.setLanguage(Locale.getDefault())
                    }
                }
            }
        } else {
            val enVoices = engine.voices?.filter { it.locale.language == "en" }
                ?.sortedByDescending { it.quality }
                .orEmpty()
            val bestEn = enVoices.firstOrNull { it.quality >= Voice.QUALITY_HIGH } ?: enVoices.firstOrNull()
            if (bestEn != null) engine.voice = bestEn
            else engine.setLanguage(Locale.US)
        }

        engine.setPitch(pitch)
        engine.setSpeechRate(rate)
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        }
        val result = engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, params, UUID.randomUUID().toString())
        if (result == TextToSpeech.ERROR) {
            mainHandler.post { onSpeakingStateChanged(false) }
        }
    }

    fun stopSpeaking() {
        tts?.stop()
        mainHandler.post { onSpeakingStateChanged(false) }
    }

    fun release() {
        mainHandler.post {
            speechRecognizer?.destroy()
            speechRecognizer = null
        }
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
