package com.example.data

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

private const val TAG = "VoiceController"

class VoiceController(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var mediaPlayer: MediaPlayer? = null

    private var activeCallLanguage: String = "Auto"
    private var activeCallCallback: ((String) -> Unit)? = null
    private var isAwaitingAiReply = false
    private var consecutiveFatalErrors = 0
    private var pendingRestartRunnable: Runnable? = null

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _isLiveCallActive = MutableStateFlow(false)
    val isLiveCallActive: StateFlow<Boolean> = _isLiveCallActive.asStateFlow()

    private val _isCallMuted = MutableStateFlow(false)
    val isCallMuted: StateFlow<Boolean> = _isCallMuted.asStateFlow()

    private val _isEarpieceMode = MutableStateFlow(false)
    val isEarpieceMode: StateFlow<Boolean> = _isEarpieceMode.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    init {
        textToSpeech = TextToSpeech(appContext) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        onSpeechFinished()
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        onSpeechFinished()
                    }
                })
            }
        }
    }

    fun startLiveCall(language: String, onUserTurn: (String) -> Unit) {
        mainHandler.post {
            activeCallLanguage = language
            activeCallCallback = onUserTurn
            _isLiveCallActive.value = true
            _isCallMuted.value = false
            isAwaitingAiReply = false
            consecutiveFatalErrors = 0
            _voiceError.value = null
            if (!_isListening.value && !_isSpeaking.value) {
                startRecognizerInternal(language, onUserTurn)
            }
        }
    }

    fun updateLiveCallLanguage(language: String) {
        activeCallLanguage = language
    }

    fun setCallMuted(muted: Boolean) {
        mainHandler.post {
            _isCallMuted.value = muted
            if (muted) {
                cancelPendingRestart()
                stopListeningInternal()
            } else if (_isLiveCallActive.value && !_isSpeaking.value && !isAwaitingAiReply) {
                val callback = activeCallCallback
                if (callback != null) {
                    startRecognizerInternal(activeCallLanguage, callback)
                }
            }
        }
    }

    fun interruptAndListen() {
        mainHandler.post {
            stopSpeakingInternal()
            isAwaitingAiReply = false
            _isCallMuted.value = false
            if (_isLiveCallActive.value) {
                val callback = activeCallCallback
                if (callback != null) {
                    startRecognizerInternal(activeCallLanguage, callback)
                }
            }
        }
    }

    fun endLiveCall() {
        mainHandler.post {
            _isLiveCallActive.value = false
            _isCallMuted.value = false
            isAwaitingAiReply = false
            activeCallCallback = null
            cancelPendingRestart()
            stopListeningInternal()
            stopSpeakingInternal()
            setEarpieceMode(false)
        }
    }

    fun notifyAiTurnStarted() {
        isAwaitingAiReply = true
        cancelPendingRestart()
    }

    fun resumeLiveCallIfNeeded(delayMs: Long = 500L) {
        isAwaitingAiReply = false
        scheduleCallRestart(delayMs)
    }

    fun startListening(language: String, onFinalResult: (String) -> Unit) {
        mainHandler.post {
            startRecognizerInternal(language, onFinalResult)
        }
    }

    private fun startRecognizerInternal(language: String, onFinalResult: (String) -> Unit) {
        cancelPendingRestart()
        _voiceError.value = null
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            _voiceError.value = "Speech recognition service is unavailable on this device."
            return
        }

        stopSpeakingInternal()
        _partialTranscript.value = ""
        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = true
                    consecutiveFatalErrors = 0
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    _audioLevel.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    _isListening.value = false
                    _audioLevel.value = 0f
                }

                override fun onError(error: Int) {
                    _isListening.value = false
                    _audioLevel.value = 0f

                    val isSilenceOrBusy = error == SpeechRecognizer.ERROR_NO_MATCH ||
                        error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                        error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY

                    if (_isLiveCallActive.value && !_isCallMuted.value && !isAwaitingAiReply && !_isSpeaking.value) {
                        if (isSilenceOrBusy) {
                            scheduleCallRestart(350L)
                            return
                        }
                        if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                            _voiceError.value = "Microphone permission is required."
                            return
                        }
                        consecutiveFatalErrors += 1
                        if (consecutiveFatalErrors <= 3) {
                            scheduleCallRestart(750L)
                        } else {
                            _voiceError.value = "Mic paused ($error). Tap orb to resume."
                        }
                    } else if (!isSilenceOrBusy && error != SpeechRecognizer.ERROR_CLIENT) {
                        _voiceError.value = "Mic error ($error). Tap mic to try again."
                    }
                }

                override fun onResults(results: Bundle?) {
                    _isListening.value = false
                    _audioLevel.value = 0f
                    consecutiveFatalErrors = 0
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull().orEmpty().trim()
                    _partialTranscript.value = text
                    if (text.isNotBlank()) {
                        if (_isLiveCallActive.value) {
                            isAwaitingAiReply = true
                        }
                        onFinalResult(text)
                    } else if (_isLiveCallActive.value && !_isCallMuted.value) {
                        scheduleCallRestart(300L)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull().orEmpty()
                    if (text.isNotBlank()) {
                        _partialTranscript.value = text
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            val localeTag = when (language) {
                "Bengali" -> "bn-BD"
                "Hindi" -> "hi-IN"
                "English" -> "en-US"
                "Spanish" -> "es-ES"
                "French" -> "fr-FR"
                else -> Locale.getDefault().toLanguageTag()
            }
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
        }
        try {
            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start speech recognizer", e)
            _isListening.value = false
            _voiceError.value = e.localizedMessage ?: "Unable to access microphone."
        }
    }

    private fun scheduleCallRestart(delayMs: Long) {
        cancelPendingRestart()
        if (!_isLiveCallActive.value || _isCallMuted.value) return
        val runnable = Runnable {
            if (_isLiveCallActive.value && !_isCallMuted.value && !isAwaitingAiReply && !_isSpeaking.value && !_isListening.value) {
                val callback = activeCallCallback ?: return@Runnable
                startRecognizerInternal(activeCallLanguage, callback)
            }
        }
        pendingRestartRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun cancelPendingRestart() {
        pendingRestartRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingRestartRunnable = null
    }

    private fun onSpeechFinished() {
        _isSpeaking.value = false
        isAwaitingAiReply = false
        if (_isLiveCallActive.value && !_isCallMuted.value) {
            scheduleCallRestart(350L)
        }
    }

    fun stopListening() {
        mainHandler.post {
            cancelPendingRestart()
            stopListeningInternal()
        }
    }

    private fun stopListeningInternal() {
        _isListening.value = false
        _audioLevel.value = 0f
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
        } catch (_: Exception) {
        }
    }

    fun speak(
        text: String,
        config: AssistantConfig,
        elevenLabsKey: String = "",
        scope: CoroutineScope? = null
    ) {
        val cleanText = text.replace(Regex("[*#`_]"), "").trim()
        if (cleanText.isBlank()) {
            onSpeechFinished()
            return
        }

        if (elevenLabsKey.isNotBlank() && scope != null) {
            scope.launch(Dispatchers.IO) {
                val played = tryElevenLabsTts(cleanText, elevenLabsKey, config)
                if (!played) {
                    mainHandler.post { speakWithSystemTts(cleanText, config) }
                }
            }
            return
        }
        mainHandler.post { speakWithSystemTts(cleanText, config) }
    }

    private fun tryElevenLabsTts(text: String, apiKey: String, config: AssistantConfig): Boolean {
        return try {
            val voiceId = "21m00Tcm4TlvDq8ikWAM"
            val payload = JSONObject()
                .put("text", text.take(1200))
                .put("model_id", "eleven_multilingual_v2")
                .toString()
            val req = Request.Builder()
                .url("https://api.elevenlabs.io/v1/text-to-speech/$voiceId")
                .addHeader("xi-api-key", apiKey.trim())
                .addHeader("Content-Type", "application/json")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return false
                val bytes = resp.body?.bytes() ?: return false
                val tempFile = File.createTempFile("lia_tts_", ".mp3", appContext.cacheDir)
                tempFile.writeBytes(bytes)
                val vol = (config.voiceVolume / 100f).coerceIn(0f, 1f)
                val filter = VoiceFilterCatalog.findById(config.voiceFilter)
                val earpiece = _isEarpieceMode.value
                applyAudioRouting(earpiece)
                mediaPlayer?.release()
                mediaPlayer = MediaPlayer().apply {
                    setAudioAttributes(buildSpeechAudioAttributes(earpiece))
                    setDataSource(tempFile.absolutePath)
                    setVolume(vol, vol)
                    setOnCompletionListener {
                        tempFile.delete()
                        onSpeechFinished()
                    }
                    setOnErrorListener { _, _, _ ->
                        tempFile.delete()
                        onSpeechFinished()
                        true
                    }
                    prepare()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        playbackParams = android.media.PlaybackParams().apply {
                            pitch = filter.pitchMultiplier.coerceIn(0.65f, 1.65f)
                            speed = (config.speechSpeed.toFloat() * filter.rateMultiplier).coerceIn(0.6f, 1.85f)
                        }
                    }
                    _isSpeaking.value = true
                    start()
                }
                true
            }
        } catch (e: Exception) {
            Log.w(TAG, "ElevenLabs TTS failed, falling back to device TTS", e)
            false
        }
    }

    private fun resolveLocale(language: String): Locale = when (language) {
        "Bengali" -> Locale.forLanguageTag("bn-BD")
        "Hindi" -> Locale.forLanguageTag("hi-IN")
        "Spanish" -> Locale.forLanguageTag("es-ES")
        "French" -> Locale.forLanguageTag("fr-FR")
        "Arabic" -> Locale.forLanguageTag("ar-SA")
        "Japanese" -> Locale.forLanguageTag("ja-JP")
        else -> Locale.getDefault()
    }

    fun toggleEarpieceMode() {
        setEarpieceMode(!_isEarpieceMode.value)
    }

    fun setEarpieceMode(enabled: Boolean) {
        _isEarpieceMode.value = enabled
        applyAudioRouting(enabled)
    }

    private fun buildSpeechAudioAttributes(earpiece: Boolean): AudioAttributes =
        AudioAttributes.Builder()
            .setUsage(
                if (earpiece) AudioAttributes.USAGE_VOICE_COMMUNICATION
                else AudioAttributes.USAGE_MEDIA
            )
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

    private fun applyAudioRouting(earpiece: Boolean) {
        try {
            if (earpiece) {
                audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val earpieceDevice = audioManager.availableCommunicationDevices
                        .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
                    if (earpieceDevice != null) {
                        audioManager.setCommunicationDevice(earpieceDevice)
                    }
                } else {
                    @Suppress("DEPRECATION")
                    audioManager.isSpeakerphoneOn = false
                }
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    audioManager.clearCommunicationDevice()
                } else {
                    @Suppress("DEPRECATION")
                    audioManager.isSpeakerphoneOn = false
                }
                audioManager.mode = AudioManager.MODE_NORMAL
            }
            if (ttsReady) {
                textToSpeech?.setAudioAttributes(buildSpeechAudioAttributes(earpiece))
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to update audio routing (earpiece=$earpiece)", e)
        }
    }

    private fun speakWithSystemTts(text: String, config: AssistantConfig) {
        if (!ttsReady) {
            onSpeechFinished()
            return
        }
        val earpiece = _isEarpieceMode.value
        applyAudioRouting(earpiece)
        val profile = VoiceCatalog.findByName(config.voiceName)
        val filter = VoiceFilterCatalog.findById(config.voiceFilter)
        textToSpeech?.language = resolveLocale(config.language)
        val combinedPitch = (profile.pitch * filter.pitchMultiplier).coerceIn(0.6f, 1.95f)
        val combinedRate = (config.speechSpeed.toFloat() * profile.rateMultiplier * filter.rateMultiplier)
            .coerceIn(0.55f, 2.2f)
        textToSpeech?.setPitch(combinedPitch)
        textToSpeech?.setSpeechRate(combinedRate)

        val streamType = if (earpiece) AudioManager.STREAM_VOICE_CALL else AudioManager.STREAM_MUSIC
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, (config.voiceVolume / 100f).coerceIn(0f, 1f))
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, streamType)
        }
        val result = textToSpeech?.speak(text, TextToSpeech.QUEUE_FLUSH, params, UUID.randomUUID().toString())
        if (result == TextToSpeech.ERROR) {
            onSpeechFinished()
        }
    }

    fun previewVoice(
        profile: VoiceProfile,
        filter: VoiceFilterProfile = VoiceFilterCatalog.findById("natural"),
        speechSpeed: Float = 1.0f
    ) {
        if (!ttsReady) return
        val earpiece = _isEarpieceMode.value
        applyAudioRouting(earpiece)
        textToSpeech?.language = Locale.US
        val combinedPitch = (profile.pitch * filter.pitchMultiplier).coerceIn(0.6f, 1.95f)
        val combinedRate = (speechSpeed * profile.rateMultiplier * filter.rateMultiplier).coerceIn(0.55f, 2.2f)
        textToSpeech?.setPitch(combinedPitch)
        textToSpeech?.setSpeechRate(combinedRate)
        val sample = if (filter.id == "natural") {
            profile.samplePhrase
        } else {
            "${profile.name} with ${filter.title}: ${filter.previewLine}"
        }
        val streamType = if (earpiece) AudioManager.STREAM_VOICE_CALL else AudioManager.STREAM_MUSIC
        val params = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, streamType)
        }
        textToSpeech?.speak(sample, TextToSpeech.QUEUE_FLUSH, params, "preview_${profile.name}_${filter.id}")
    }

    fun stopSpeaking() {
        mainHandler.post {
            stopSpeakingInternal()
        }
    }

    private fun stopSpeakingInternal() {
        _isSpeaking.value = false
        try {
            textToSpeech?.stop()
            mediaPlayer?.stop()
            mediaPlayer?.release()
            mediaPlayer = null
        } catch (_: Exception) {
        }
    }

    fun release() {
        cancelPendingRestart()
        _isLiveCallActive.value = false
        _isCallMuted.value = false
        activeCallCallback = null
        stopListeningInternal()
        stopSpeakingInternal()
        setEarpieceMode(false)
        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
        textToSpeech?.shutdown()
        textToSpeech = null
    }
}
