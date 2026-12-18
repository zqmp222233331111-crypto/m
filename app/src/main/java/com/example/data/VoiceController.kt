package com.example.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlin.math.sqrt

private const val TAG = "VoiceController"
private const val SAMPLE_RATE_HZ = 16_000
private const val FRAME_SAMPLES = 320 // 20 ms per frame at 16 kHz
private const val PRE_ROLL_FRAMES = 20 // 400 ms pre-roll so initial syllables aren't clipped
private const val SILENCE_STOP_FRAMES = 36 // ~720 ms of silence ends an utterance
private const val MIN_ACTIVE_VOICE_FRAMES = 7 // ~140 ms actual voiced speech minimum
private const val MAX_UTTERANCE_FRAMES = 750 // 15 seconds max per utterance

class VoiceController(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val geminiVoiceClient = GeminiVoiceClient()

    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var pendingSpeech: Pair<String, AssistantConfig>? = null
    private var mediaPlayer: MediaPlayer? = null
    private var activeSpeakJob: Job? = null
    private var activePreviewJob: Job? = null

    private var activeCallLanguage: String = "Auto"
    private var activeAudioCallback: ((ByteArray) -> Unit)? = null
    private var isAwaitingAiReply = false
    private var pendingRestartRunnable: Runnable? = null

    private val vadRunning = AtomicBoolean(false)
    private var vadThread: Thread? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeechDetected = MutableStateFlow(false)
    val isSpeechDetected: StateFlow<Boolean> = _isSpeechDetected.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _previewingVoiceName = MutableStateFlow<String?>(null)
    val previewingVoiceName: StateFlow<String?> = _previewingVoiceName.asStateFlow()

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
                pendingSpeech?.let { (queuedText, queuedConfig) ->
                    pendingSpeech = null
                    mainHandler.post { speakWithSystemTtsFallback(queuedText, queuedConfig) }
                }
            } else {
                Log.e(TAG, "Fallback TextToSpeech init failed with status=$status")
            }
        }
    }

    fun startLiveCall(language: String, onUserAudioTurn: (ByteArray) -> Unit) {
        mainHandler.post {
            activeCallLanguage = language
            activeAudioCallback = onUserAudioTurn
            _isLiveCallActive.value = true
            _isCallMuted.value = false
            isAwaitingAiReply = false
            _voiceError.value = null
            _partialTranscript.value = ""
            if (!_isSpeaking.value && !vadRunning.get()) {
                startSilentVadLoop()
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
                stopVadLoop()
            } else if (_isLiveCallActive.value && !_isSpeaking.value && !isAwaitingAiReply) {
                startSilentVadLoop()
            }
        }
    }

    fun interruptAndListen() {
        mainHandler.post {
            stopSpeakingInternal()
            isAwaitingAiReply = false
            _isCallMuted.value = false
            _voiceError.value = null
            if (_isLiveCallActive.value) {
                startSilentVadLoop()
            }
        }
    }

    fun endLiveCall() {
        mainHandler.post {
            _isLiveCallActive.value = false
            _isCallMuted.value = false
            isAwaitingAiReply = false
            activeAudioCallback = null
            _partialTranscript.value = ""
            _voiceError.value = null
            cancelPendingRestart()
            stopVadLoop()
            stopSpeakingInternal()
            setEarpieceMode(false)
        }
    }

    fun notifyAiTurnStarted() {
        isAwaitingAiReply = true
        cancelPendingRestart()
        stopVadLoop()
    }

    fun resumeLiveCallIfNeeded(delayMs: Long = 300L) {
        isAwaitingAiReply = false
        scheduleCallRestart(delayMs)
    }

    private fun startSilentVadLoop() {
        cancelPendingRestart()
        if (vadRunning.get()) return
        if (_isCallMuted.value || !_isLiveCallActive.value) return

        val hasMic = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            _voiceError.value = "Microphone permission is required."
            _isListening.value = false
            return
        }

        _voiceError.value = null
        vadRunning.set(true)
        _isListening.value = true
        _isSpeechDetected.value = false

        vadThread = thread(start = true, name = "LiaSilentVadThread") {
            val minBufBytes = AudioRecord.getMinBufferSize(
                SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(FRAME_SAMPLES * 4)

            var recorder: AudioRecord? = null
            try {
                recorder = createAudioRecord(minBufBytes * 2)
                if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                    mainHandler.post {
                        _voiceError.value = "Unable to initialize microphone."
                        _isListening.value = false
                    }
                    vadRunning.set(false)
                    return@thread
                }

                recorder.startRecording()

                val frameBuffer = ShortArray(FRAME_SAMPLES)
                val preRoll = ArrayDeque<ShortArray>(PRE_ROLL_FRAMES + 2)
                val capturedPcm = ByteArrayOutputStream()

                var calibrationFrames = 0
                var noiseAccumulator = 0.0
                var noiseFloor = 140.0

                var speechActive = false
                var consecutiveLoudFrames = 0
                var silenceFramesAfterSpeech = 0
                var totalSpeechWindowFrames = 0
                var voicedFramesCount = 0

                while (vadRunning.get() && _isLiveCallActive.value && !_isCallMuted.value) {
                    val read = recorder.read(frameBuffer, 0, FRAME_SAMPLES)
                    if (read <= 0) continue

                    val rms = computeRms(frameBuffer, read)
                    val level = ((rms - 60.0) / 1800.0).toFloat().coerceIn(0f, 1f)
                    _audioLevel.value = level

                    if (calibrationFrames < 14) {
                        noiseAccumulator += rms
                        calibrationFrames += 1
                        if (calibrationFrames == 14) {
                            noiseFloor = (noiseAccumulator / 14.0).coerceIn(60.0, 650.0)
                        }
                        if (preRoll.size >= PRE_ROLL_FRAMES) preRoll.removeFirst()
                        preRoll.addLast(frameBuffer.copyOf(read))
                        continue
                    }

                    val speechThreshold = (noiseFloor * 2.1).coerceIn(200.0, 1400.0)
                    val isLoud = rms >= speechThreshold

                    if (!speechActive) {
                        if (!isLoud) {
                            noiseFloor = (noiseFloor * 0.95 + rms * 0.05).coerceIn(60.0, 650.0)
                            consecutiveLoudFrames = 0
                        } else {
                            consecutiveLoudFrames += 1
                        }

                        if (preRoll.size >= PRE_ROLL_FRAMES) preRoll.removeFirst()
                        preRoll.addLast(frameBuffer.copyOf(read))

                        if (consecutiveLoudFrames >= 2) {
                            speechActive = true
                            _isSpeechDetected.value = true
                            silenceFramesAfterSpeech = 0
                            totalSpeechWindowFrames = consecutiveLoudFrames
                            voicedFramesCount = consecutiveLoudFrames
                            capturedPcm.reset()
                            while (preRoll.isNotEmpty()) {
                                writeShortsLittleEndian(capturedPcm, preRoll.removeFirst())
                            }
                        }
                    } else {
                        writeShortsLittleEndian(capturedPcm, frameBuffer, read)
                        totalSpeechWindowFrames += 1

                        if (isLoud) {
                            silenceFramesAfterSpeech = 0
                            voicedFramesCount += 1
                        } else {
                            silenceFramesAfterSpeech += 1
                        }

                        val endedBySilence = silenceFramesAfterSpeech >= SILENCE_STOP_FRAMES
                        val reachedMaxLength = totalSpeechWindowFrames >= MAX_UTTERANCE_FRAMES

                        if (endedBySilence || reachedMaxLength) {
                            if (voicedFramesCount >= MIN_ACTIVE_VOICE_FRAMES) {
                                val wavBytes = wrapPcmAsWav(capturedPcm.toByteArray(), SAMPLE_RATE_HZ)
                                vadRunning.set(false)
                                _isListening.value = false
                                _isSpeechDetected.value = false
                                _audioLevel.value = 0f
                                isAwaitingAiReply = true
                                mainHandler.post {
                                    activeAudioCallback?.invoke(wavBytes)
                                }
                                break
                            } else {
                                speechActive = false
                                _isSpeechDetected.value = false
                                consecutiveLoudFrames = 0
                                silenceFramesAfterSpeech = 0
                                totalSpeechWindowFrames = 0
                                voicedFramesCount = 0
                                capturedPcm.reset()
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Silent VAD loop error", e)
                mainHandler.post {
                    _voiceError.value = "Mic paused. Tap orb to resume."
                }
            } finally {
                vadRunning.set(false)
                _isListening.value = false
                _isSpeechDetected.value = false
                _audioLevel.value = 0f
                try {
                    recorder?.stop()
                } catch (_: Exception) {
                }
                try {
                    recorder?.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun createAudioRecord(bufferSizeBytes: Int): AudioRecord? {
        // VOICE_RECOGNITION and MIC capture natural speech levels cleanly on Samsung/Android phones
        val sources = listOf(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC,
            MediaRecorder.AudioSource.VOICE_COMMUNICATION
        )
        for (source in sources) {
            try {
                val record = AudioRecord(
                    source,
                    SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSizeBytes
                )
                if (record.state == AudioRecord.STATE_INITIALIZED) {
                    return record
                }
                record.release()
            } catch (e: SecurityException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "AudioRecord failed for source=$source", e)
            }
        }
        return null
    }

    private fun stopVadLoop() {
        vadRunning.set(false)
        _isListening.value = false
        _isSpeechDetected.value = false
        _audioLevel.value = 0f
        vadThread = null
    }

    private fun computeRms(samples: ShortArray, count: Int): Double {
        var sum = 0.0
        for (i in 0 until count) {
            val s = samples[i].toDouble()
            sum += s * s
        }
        return sqrt(sum / count.coerceAtLeast(1))
    }

    private fun writeShortsLittleEndian(out: ByteArrayOutputStream, data: ShortArray, len: Int = data.size) {
        for (i in 0 until len) {
            val v = data[i].toInt()
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
        }
    }

    private fun wrapPcmAsWav(pcmData: ByteArray, sampleRate: Int): ByteArray {
        val totalDataLen = pcmData.size + 36
        val byteRate = sampleRate * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalDataLen)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1)
            putShort(1)
            putInt(sampleRate)
            putInt(byteRate)
            putShort(2)
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcmData.size)
        }.array()
        return ByteArray(44 + pcmData.size).also { wav ->
            System.arraycopy(header, 0, wav, 0, 44)
            System.arraycopy(pcmData, 0, wav, 44, pcmData.size)
        }
    }

    private fun scheduleCallRestart(delayMs: Long) {
        cancelPendingRestart()
        if (!_isLiveCallActive.value || _isCallMuted.value) return
        val runnable = Runnable {
            if (_isLiveCallActive.value && !_isCallMuted.value && !isAwaitingAiReply && !_isSpeaking.value && !vadRunning.get()) {
                startSilentVadLoop()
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
            scheduleCallRestart(260L)
        }
    }

    fun speak(
        text: String,
        config: AssistantConfig,
        geminiKey: String = "",
        scope: CoroutineScope? = null
    ) {
        val cleanText = text.replace(Regex("[*#`_]"), "").trim()
        if (cleanText.isBlank()) {
            onSpeechFinished()
            return
        }

        mainHandler.post {
            stopVadLoop()
        }

        activeSpeakJob?.cancel()
        if (geminiKey.isNotBlank() && scope != null) {
            activeSpeakJob = scope.launch {
                val wavBytes = geminiVoiceClient.synthesizeSpeechWav(
                    text = cleanText.take(1200),
                    voiceName = config.voiceName,
                    apiKey = geminiKey,
                    usePreviewCache = false
                )
                if (wavBytes != null) {
                    playWavBytes(
                        wavBytes = wavBytes,
                        volume = (config.voiceVolume / 100f).coerceIn(0.15f, 1f),
                        filter = VoiceFilterCatalog.findById(config.voiceFilter),
                        speechSpeed = config.speechSpeed.toFloat(),
                        onCompleted = { onSpeechFinished() }
                    )
                } else {
                    mainHandler.post { speakWithSystemTtsFallback(cleanText, config) }
                }
            }
            return
        }
        mainHandler.post { speakWithSystemTtsFallback(cleanText, config) }
    }

    fun previewVoice(
        profile: VoiceProfile,
        filter: VoiceFilterProfile = VoiceFilterCatalog.findById("natural"),
        speechSpeed: Float = 1.0f,
        geminiKey: String = "",
        scope: CoroutineScope? = null
    ) {
        activePreviewJob?.cancel()
        stopSpeakingInternal()

        val sample = if (filter.id == "natural") {
            profile.samplePhrase
        } else {
            "${profile.samplePhrase} ${filter.previewLine}"
        }

        if (geminiKey.isNotBlank() && scope != null) {
            _previewingVoiceName.value = profile.name
            activePreviewJob = scope.launch {
                try {
                    val wavBytes = geminiVoiceClient.synthesizeSpeechWav(
                        text = sample,
                        voiceName = profile.name,
                        apiKey = geminiKey,
                        usePreviewCache = true
                    )
                    if (wavBytes != null) {
                        playWavBytes(
                            wavBytes = wavBytes,
                            volume = 1f,
                            filter = filter,
                            speechSpeed = speechSpeed,
                            onCompleted = { _isSpeaking.value = false }
                        )
                    } else {
                        mainHandler.post { previewSystemTtsFallback(sample, profile, filter, speechSpeed) }
                    }
                } finally {
                    _previewingVoiceName.value = null
                }
            }
            return
        }

        mainHandler.post { previewSystemTtsFallback(sample, profile, filter, speechSpeed) }
    }

    private fun playWavBytes(
        wavBytes: ByteArray,
        volume: Float,
        filter: VoiceFilterProfile,
        speechSpeed: Float,
        onCompleted: () -> Unit
    ) {
        mainHandler.post {
            try {
                val tempFile = File.createTempFile("lia_gemini_", ".wav", appContext.cacheDir)
                tempFile.writeBytes(wavBytes)
                val earpiece = _isEarpieceMode.value
                applyAudioRouting(earpiece)
                mediaPlayer?.release()
                mediaPlayer = MediaPlayer().apply {
                    setAudioAttributes(buildSpeechAudioAttributes(earpiece))
                    setDataSource(tempFile.absolutePath)
                    setVolume(volume, volume)
                    setOnCompletionListener {
                        tempFile.delete()
                        onCompleted()
                    }
                    setOnErrorListener { _, _, _ ->
                        tempFile.delete()
                        onCompleted()
                        true
                    }
                    prepare()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        playbackParams = android.media.PlaybackParams().apply {
                            pitch = filter.pitchMultiplier.coerceIn(0.75f, 1.45f)
                            speed = (speechSpeed * filter.rateMultiplier).coerceIn(0.65f, 1.75f)
                        }
                    }
                    _isSpeaking.value = true
                    start()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed playing Gemini WAV audio", e)
                onCompleted()
            }
        }
    }

    private fun resolveLocale(language: String, text: String = ""): Locale {
        if (language == "Auto") {
            val hasBengali = text.any { it in '\u0980'..'\u09FF' }
            val hasHindi = text.any { it in '\u0900'..'\u097F' }
            return when {
                hasBengali -> Locale.forLanguageTag("bn-BD")
                hasHindi -> Locale.forLanguageTag("hi-IN")
                else -> Locale.getDefault()
            }
        }
        return when (language) {
            "Bengali" -> Locale.forLanguageTag("bn-BD")
            "Hindi" -> Locale.forLanguageTag("hi-IN")
            "Spanish" -> Locale.forLanguageTag("es-ES")
            "French" -> Locale.forLanguageTag("fr-FR")
            "Arabic" -> Locale.forLanguageTag("ar-SA")
            "Japanese" -> Locale.forLanguageTag("ja-JP")
            else -> Locale.getDefault()
        }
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

    private fun speakWithSystemTtsFallback(text: String, config: AssistantConfig) {
        if (!ttsReady) {
            pendingSpeech = text to config
            return
        }
        val earpiece = _isEarpieceMode.value
        applyAudioRouting(earpiece)
        val profile = VoiceCatalog.findByName(config.voiceName)
        val filter = VoiceFilterCatalog.findById(config.voiceFilter)
        val targetLocale = resolveLocale(config.language, text)
        val langRes = textToSpeech?.setLanguage(targetLocale)
        if (langRes == TextToSpeech.LANG_MISSING_DATA || langRes == TextToSpeech.LANG_NOT_SUPPORTED) {
            textToSpeech?.language = Locale.US
        }
        val combinedPitch = (profile.pitch * filter.pitchMultiplier).coerceIn(0.6f, 1.85f)
        val combinedRate = (config.speechSpeed.toFloat() * profile.rateMultiplier * filter.rateMultiplier)
            .coerceIn(0.55f, 2.0f)
        textToSpeech?.setPitch(combinedPitch)
        textToSpeech?.setSpeechRate(combinedRate)

        val streamType = if (earpiece) AudioManager.STREAM_VOICE_CALL else AudioManager.STREAM_MUSIC
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, (config.voiceVolume / 100f).coerceIn(0.2f, 1f))
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, streamType)
        }
        val result = textToSpeech?.speak(text, TextToSpeech.QUEUE_FLUSH, params, UUID.randomUUID().toString())
        if (result == TextToSpeech.ERROR) {
            Log.e(TAG, "Fallback TextToSpeech.speak returned ERROR")
            onSpeechFinished()
        } else {
            _isSpeaking.value = true
        }
    }

    private fun previewSystemTtsFallback(
        sample: String,
        profile: VoiceProfile,
        filter: VoiceFilterProfile,
        speechSpeed: Float
    ) {
        if (!ttsReady) return
        val earpiece = _isEarpieceMode.value
        applyAudioRouting(earpiece)
        textToSpeech?.language = Locale.US
        val combinedPitch = (profile.pitch * filter.pitchMultiplier).coerceIn(0.6f, 1.85f)
        val combinedRate = (speechSpeed * profile.rateMultiplier * filter.rateMultiplier).coerceIn(0.55f, 2.0f)
        textToSpeech?.setPitch(combinedPitch)
        textToSpeech?.setSpeechRate(combinedRate)
        val streamType = if (earpiece) AudioManager.STREAM_VOICE_CALL else AudioManager.STREAM_MUSIC
        val params = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, streamType)
        }
        textToSpeech?.speak(sample, TextToSpeech.QUEUE_FLUSH, params, "preview_${profile.name}_${filter.id}")
    }

    fun stopSpeaking() {
        mainHandler.post {
            activeSpeakJob?.cancel()
            activePreviewJob?.cancel()
            _previewingVoiceName.value = null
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
        activeSpeakJob?.cancel()
        activePreviewJob?.cancel()
        _isLiveCallActive.value = false
        _isCallMuted.value = false
        activeAudioCallback = null
        stopVadLoop()
        stopSpeakingInternal()
        setEarpieceMode(false)
        textToSpeech?.shutdown()
        textToSpeech = null
    }
}
