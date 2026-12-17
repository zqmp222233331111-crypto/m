package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TAG = "LiaAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class TwoPartSystemPrompt(
    val partOneCore: String,
    val partTwoCustom: String,
    val combinedInstruction: String
)

data class VoiceAudioAiResult(
    val userTranscript: String,
    val assistantReply: String
)

class LiaAiRepository(context: Context) {

    private val appContext = context.applicationContext

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .build()
    }

    private var groqKeyIndex = 0

    @Volatile
    private var cachedRestModelId: String? = null

    private fun isFirebaseInitialized(): Boolean {
        if (FirebaseApp.getApps(appContext).isNotEmpty()) return true
        return runCatching {
            FirebaseApp.initializeApp(appContext) != null
        }.getOrDefault(false)
    }

    fun buildTwoPartSystemPrompt(
        config: AssistantConfig,
        mode: String = "chat",
        deviceControlStatus: String = ""
    ): TwoPartSystemPrompt {
        val baseCore = config.secretPartOneSystemPrompt
            .ifBlank { AssistantConfig.DEFAULT_PART_ONE_CORE_PROMPT }

        val lengthGuidance = when (config.responseStyle) {
            "Concise" -> "Keep replies short and crisp (1-3 sentences unless asked for detail)."
            "Detailed" -> "Give thorough, rich, and well-explained responses."
            else -> "Balance clarity and depth naturally."
        }

        val languageGuidance = if (config.language == "Auto") {
            "Detect the user's spoken/written language automatically (including Bengali, English, Hindi) and reply naturally in that same language."
        } else {
            "Always reply in ${config.language} unless the user asks otherwise."
        }

        val modeGuidance = when (mode) {
            "voice" -> "This is a live spoken voice conversation. Speak naturally in 1-3 warm sentences without markdown tables, bullet clutter, or code blocks."
            "write" -> "Focus on structured, polished writing, notes, code, or creative content."
            else -> ""
        }

        val preset = PersonalityCatalog.findById(config.personalityId)

        val phoneControlGuidance = """
            [PHONE & ACCESSIBILITY CONTROL]
            You can directly control the user's Android phone whenever they ask to perform a task on the device.
            First write a brief, natural spoken confirmation in the user's language (never mention JSON or action tags).
            Then append one or more action blocks at the very end using EXACTLY this format:
            [[ACTION:{"type":"..."}]]
            Supported action objects:
            - {"type":"open_app","app":"YouTube"}
            - {"type":"call","target":"Mom or 017..."}
            - {"type":"send_sms","recipient":"Mom","message":"Hello"}
            - {"type":"whatsapp","recipient":"Rahim","message":"Hi"}
            - {"type":"search_web","query":"weather in Dhaka"}
            - {"type":"search_youtube","query":"Bangla song"}
            - {"type":"play_music","query":"lofi beats"}
            - {"type":"set_alarm","hour":7,"minute":30,"label":"Wake up"}
            - {"type":"set_timer","seconds":300,"label":"Tea"}
            - {"type":"flashlight","enabled":true}
            - {"type":"volume","action":"up|down|mute|unmute|max"}
            - {"type":"media","action":"play|pause|next|previous"}
            - {"type":"open_settings","panel":"wifi|bluetooth|display|sound|battery|location|accessibility|general"}
            - {"type":"open_camera","video":false}
            - {"type":"tap","target":"Button or visible text"}
            - {"type":"type_text","text":"text to type","field":"optional hint"}
            - {"type":"scroll","direction":"down|up|left|right"}
            - {"type":"system_nav","action":"back|home|recents|notifications|quick_settings|screenshot|lock_screen"}
            - {"type":"read_screen"}
            Only output [[ACTION:...]] when the user asks you to perform a phone/app/screen action.
            ${if (deviceControlStatus.isNotBlank()) "\n$deviceControlStatus" else ""}
        """.trimIndent()

        val partOneBuilder = StringBuilder()
        partOneBuilder.appendLine("[PART 1 — CORE SYSTEM PROMPT]")
        partOneBuilder.appendLine(baseCore.trim())
        partOneBuilder.appendLine("Assistant Name: ${config.assistantName.ifBlank { "Lia" }}.")
        if (config.customUserName.isNotBlank()) {
            partOneBuilder.appendLine("Address the user as: ${config.customUserName.trim()}.")
        }
        partOneBuilder.appendLine(languageGuidance)
        partOneBuilder.appendLine(lengthGuidance)
        if (modeGuidance.isNotBlank()) partOneBuilder.appendLine(modeGuidance)
        if (config.personalityId != "custom") {
            partOneBuilder.appendLine("Active Personality (${preset.title}): ${preset.systemInstruction}")
        }
        partOneBuilder.appendLine()
        partOneBuilder.appendLine(phoneControlGuidance)

        val partTwoBuilder = StringBuilder()
        if (config.personalityId == "custom") {
            val ownerRules = config.secretPartTwoCustomPrompt.trim()
            val userName = config.customUserName.trim()
            val relation = config.customRelationship.trim()
            val userPersona = config.customPersonalityPrompt.trim()
            if (ownerRules.isNotBlank() || userName.isNotBlank() || relation.isNotBlank() || userPersona.isNotBlank()) {
                partTwoBuilder.appendLine("[PART 2 — CUSTOM MODE SYSTEM PROMPT]")
                if (ownerRules.isNotBlank()) {
                    partTwoBuilder.appendLine(ownerRules)
                }
                if (userName.isNotBlank()) {
                    partTwoBuilder.appendLine("User's Preferred Name (always call them this): $userName")
                }
                if (relation.isNotBlank()) {
                    partTwoBuilder.appendLine("Relationship with User: $relation")
                }
                if (userPersona.isNotBlank()) {
                    partTwoBuilder.appendLine("Detailed Custom Behavior & Description: $userPersona")
                }
            }
        }

        val partOne = partOneBuilder.toString().trim()
        val partTwo = partTwoBuilder.toString().trim()
        val combined = if (partTwo.isNotBlank()) "$partOne\n\n$partTwo" else partOne
        return TwoPartSystemPrompt(partOne, partTwo, combined)
    }

    private fun createTextModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String
    ): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(systemPrompt) }
        )

    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamChatReply(
        historyMessages: List<ChatMessage>,
        userPrompt: String,
        config: AssistantConfig,
        mode: String,
        localKeys: LocalApiKeys,
        deviceControlStatus: String = "",
        onChunk: (String) -> Unit
    ): String {
        val systemPrompt = buildTwoPartSystemPrompt(config, mode, deviceControlStatus).combinedInstruction
        val personalGeminiKey = localKeys.geminiKey.trim()
        val groqKeyList = parseGroqKeys(localKeys.groqKeys)

        // 1. Optional BYOK Groq path for fast typed chat if user saved Groq keys
        if (mode != "voice" && groqKeyList.isNotEmpty() && personalGeminiKey.isBlank()) {
            val groqReply = tryGroqChatWithRotation(
                keys = groqKeyList,
                systemPrompt = systemPrompt,
                historyMessages = historyMessages,
                userPrompt = userPrompt
            )
            if (!groqReply.isNullOrBlank()) {
                onChunk(groqReply)
                return groqReply
            }
        }

        // 2. User-provided Gemini API key in Connections
        if (personalGeminiKey.isNotBlank()) {
            val preferredModel = resolveFirebaseModelPair(config.voiceModel).first
            val restResult = callDirectGeminiRest(
                apiKey = personalGeminiKey,
                preferredModelId = preferredModel,
                systemPrompt = systemPrompt,
                historyMessages = historyMessages,
                userText = userPrompt,
                wavBytes = null
            )
            if (!restResult.text.isNullOrBlank()) {
                onChunk(restResult.text)
                return restResult.text
            }
            if (groqKeyList.isNotEmpty()) {
                val groqReply = tryGroqChatWithRotation(groqKeyList, systemPrompt, historyMessages, userPrompt)
                if (!groqReply.isNullOrBlank()) {
                    onChunk(groqReply)
                    return groqReply
                }
            }
            if (!isFirebaseInitialized()) {
                throw IllegalStateException(
                    restResult.errorMessage ?: "Gemini API key request failed. Check your key in Connections."
                )
            }
        }

        // 3. Built-in Firebase AI Logic (only when FirebaseApp is initialized)
        if (!isFirebaseInitialized()) {
            if (groqKeyList.isNotEmpty()) {
                val groqReply = tryGroqChatWithRotation(groqKeyList, systemPrompt, historyMessages, userPrompt)
                if (!groqReply.isNullOrBlank()) {
                    onChunk(groqReply)
                    return groqReply
                }
            }
            throw IllegalStateException(
                "Add a free Gemini or Groq key in Settings → Connections to start chatting."
            )
        }

        val (primaryName, primaryThinking) = resolveFirebaseModelPair(config.voiceModel)
        val (fallbackName, fallbackThinking) = resolveFallbackModelPair(primaryName)
        val primary = createTextModel(primaryName, primaryThinking, systemPrompt)
        val fallback = createTextModel(fallbackName, fallbackThinking, systemPrompt)

        val history: List<Content> = historyMessages
            .takeLast(16)
            .filter { it.text.isNotBlank() }
            .map { msg ->
                val role = if (msg.sender == "assistant") "model" else "user"
                content(role) { text(msg.text) }
            }

        return try {
            runWithFallback(primary, fallback) { model ->
                val chat = model.startChat(history = history)
                val accumulated = StringBuilder()
                chat.sendMessageStream(userPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onChunk(accumulated.toString())
                    }
                }
                accumulated.toString()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (groqKeyList.isNotEmpty()) {
                val groqReply = tryGroqChatWithRotation(groqKeyList, systemPrompt, historyMessages, userPrompt)
                if (!groqReply.isNullOrBlank()) {
                    onChunk(groqReply)
                    return groqReply
                }
            }
            throw mapFriendlyAiException(e, personalGeminiKey, groqKeyList)
        }
    }

    suspend fun processVoiceAudioTurn(
        wavBytes: ByteArray,
        historyMessages: List<ChatMessage>,
        config: AssistantConfig,
        localKeys: LocalApiKeys,
        deviceControlStatus: String,
        onChunk: (String) -> Unit
    ): VoiceAudioAiResult {
        val systemPrompt = buildTwoPartSystemPrompt(config, "voice", deviceControlStatus).combinedInstruction
        val personalGeminiKey = localKeys.geminiKey.trim()
        val groqKeyList = parseGroqKeys(localKeys.groqKeys)
        val audioDirective = "Listen carefully to the user's spoken audio and reply naturally. " +
            "If the audio is only silence or background noise with no intelligible speech, respond with exactly [[NO_SPEECH]]."

        // 1. User-saved personal Gemini API key (multimodal audio directly!)
        if (personalGeminiKey.isNotBlank()) {
            val preferredModel = resolveFirebaseModelPair(config.voiceModel).first
            val restResult = callDirectGeminiRest(
                apiKey = personalGeminiKey,
                preferredModelId = preferredModel,
                systemPrompt = systemPrompt,
                historyMessages = historyMessages,
                userText = audioDirective,
                wavBytes = wavBytes
            )
            if (!restResult.text.isNullOrBlank()) {
                onChunk(restResult.text)
                return VoiceAudioAiResult(userTranscript = "[Voice]", assistantReply = restResult.text)
            }
            if (!isFirebaseInitialized() && groqKeyList.isEmpty()) {
                throw IllegalStateException(
                    restResult.errorMessage ?: "Gemini API key request failed. Check your key in Connections."
                )
            }
        }

        // 2. Groq Whisper + Chat if user saved Groq keys
        if (groqKeyList.isNotEmpty()) {
            val transcript = tryGroqTranscribe(groqKeyList, wavBytes, config.language)
            if (!transcript.isNullOrBlank()) {
                val groqReply = tryGroqChatWithRotation(groqKeyList, systemPrompt, historyMessages, transcript)
                if (!groqReply.isNullOrBlank()) {
                    onChunk(groqReply)
                    return VoiceAudioAiResult(userTranscript = transcript, assistantReply = groqReply)
                }
            }
        }

        // 3. Built-in Firebase AI Logic with direct inline audio
        if (!isFirebaseInitialized()) {
            throw IllegalStateException(
                "Add a free Gemini or Groq key in Settings → Connections to start live voice calls."
            )
        }

        val (primaryName, primaryThinking) = resolveFirebaseModelPair(config.voiceModel)
        val (fallbackName, fallbackThinking) = resolveFallbackModelPair(primaryName)
        val primary = createTextModel(primaryName, primaryThinking, systemPrompt)
        val fallback = createTextModel(fallbackName, fallbackThinking, systemPrompt)

        val history: List<Content> = historyMessages
            .takeLast(12)
            .filter { it.text.isNotBlank() }
            .map { msg ->
                val role = if (msg.sender == "assistant") "model" else "user"
                content(role) { text(msg.text) }
            }

        val audioPrompt = content("user") {
            inlineData(wavBytes, "audio/wav")
            text(audioDirective)
        }

        return try {
            val reply = runWithFallback(primary, fallback) { model ->
                val chat = model.startChat(history = history)
                val accumulated = StringBuilder()
                chat.sendMessageStream(audioPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onChunk(accumulated.toString())
                    }
                }
                accumulated.toString()
            }
            VoiceAudioAiResult(userTranscript = "[Voice]", assistantReply = reply)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw mapFriendlyAiException(e, personalGeminiKey, groqKeyList)
        }
    }

    private fun resolveFirebaseModelPair(voiceModel: String): Pair<String, ThinkingLevel> =
        when (voiceModel) {
            "Gemini 3.8 Flash" -> "gemini-3.8-flash" to ThinkingLevel.LOW
            "Gemini 3.5 Flash-Lite" -> "gemini-3.5-flash-lite" to ThinkingLevel.MINIMAL
            "Gemini 4 Argon" -> "gemini-4-argon" to ThinkingLevel.LOW
            else -> "gemini-4-hydrogen" to ThinkingLevel.LOW
        }

    private fun resolveFallbackModelPair(primaryName: String): Pair<String, ThinkingLevel> =
        if (primaryName == "gemini-3.5-flash-lite") {
            "gemini-4-hydrogen" to ThinkingLevel.LOW
        } else {
            "gemini-3.5-flash-lite" to ThinkingLevel.MINIMAL
        }

    private fun parseGroqKeys(raw: String): List<String> =
        raw.split(",").map { it.trim() }.filter { it.startsWith("gsk_") }

    private fun mapFriendlyAiException(
        e: Exception,
        personalGeminiKey: String,
        groqKeys: List<String>
    ): Exception {
        val msg = e.message.orEmpty()
        val lower = msg.lowercase()
        val isInitOrAuth = "app check" in lower ||
            "403" in lower ||
            "firebaseapp" in lower ||
            "initializeapp" in lower
        return if (isInitOrAuth && personalGeminiKey.isBlank() && groqKeys.isEmpty()) {
            IllegalStateException(
                "Add a free Gemini or Groq key in Settings → Connections so voice works in this APK."
            )
        } else {
            e
        }
    }

    private data class RestGeminiResult(
        val text: String?,
        val errorMessage: String?,
        val isAuthFailure: Boolean = false
    )

    private suspend fun callDirectGeminiRest(
        apiKey: String,
        preferredModelId: String,
        systemPrompt: String,
        historyMessages: List<ChatMessage>,
        userText: String,
        wavBytes: ByteArray?
    ): RestGeminiResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val contentsArray = JSONArray().apply {
            historyMessages.takeLast(10).forEach { msg ->
                if (msg.text.isNotBlank()) {
                    put(
                        JSONObject()
                            .put("role", if (msg.sender == "assistant") "model" else "user")
                            .put("parts", JSONArray().put(JSONObject().put("text", msg.text)))
                    )
                }
            }
            val currentParts = JSONArray().apply {
                if (wavBytes != null && wavBytes.isNotEmpty()) {
                    put(
                        JSONObject().put(
                            "inline_data",
                            JSONObject()
                                .put("mime_type", "audio/wav")
                                .put("data", Base64.encodeToString(wavBytes, Base64.NO_WRAP))
                        )
                    )
                }
                put(JSONObject().put("text", userText))
            }
            put(JSONObject().put("role", "user").put("parts", currentParts))
        }

        val payload = JSONObject()
            .put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
            .put("contents", contentsArray)
            .toString()

        val candidateModels = linkedSetOf<String>().apply {
            cachedRestModelId?.takeIf { it.isNotBlank() }?.let { add(it) }
            if (preferredModelId.isNotBlank()) add(preferredModelId)
            add("gemini-3.8-flash")
            add("gemini-3.5-flash-lite")
            add("gemini-4-hydrogen")
            add("gemini-4-argon")
            add("gemini-2.5-flash")
        }.toList()

        var firstError: String? = null
        for (modelId in candidateModels) {
            val attempt = executeGeminiRestAttempt(cleanKey, modelId, payload)
            if (!attempt.text.isNullOrBlank()) {
                cachedRestModelId = modelId
                return@withContext attempt
            }
            if (cachedRestModelId == modelId) {
                cachedRestModelId = null
            }
            if (attempt.isAuthFailure) {
                return@withContext attempt
            }
            if (firstError == null && !attempt.errorMessage.isNullOrBlank()) {
                firstError = attempt.errorMessage
            }
        }

        // Auto-discover active generateContent models from Gemini API if all static IDs failed
        val discovered = discoverAvailableGeminiModels(cleanKey)
            .filterNot { it in candidateModels }
            .take(4)
        for (modelId in discovered) {
            val attempt = executeGeminiRestAttempt(cleanKey, modelId, payload)
            if (!attempt.text.isNullOrBlank()) {
                cachedRestModelId = modelId
                return@withContext attempt
            }
            if (attempt.isAuthFailure) {
                return@withContext attempt
            }
            if (firstError == null && !attempt.errorMessage.isNullOrBlank()) {
                firstError = attempt.errorMessage
            }
        }

        RestGeminiResult(null, firstError ?: "Could not reach Gemini API with this key.")
    }

    private fun executeGeminiRestAttempt(
        apiKey: String,
        modelId: String,
        payload: String
    ): RestGeminiResult {
        return try {
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent?key=$apiKey"
            val req = Request.Builder()
                .url(url)
                .addHeader("Content-Type", "application/json")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val rawBody = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    val json = JSONObject(rawBody)
                    val parts = json.optJSONArray("candidates")
                        ?.optJSONObject(0)
                        ?.optJSONObject("content")
                        ?.optJSONArray("parts")
                    if (parts != null) {
                        val sb = StringBuilder()
                        for (i in 0 until parts.length()) {
                            sb.append(parts.optJSONObject(i)?.optString("text").orEmpty())
                        }
                        val text = sb.toString().trim()
                        if (text.isNotBlank()) {
                            return RestGeminiResult(text, null)
                        }
                    }
                    RestGeminiResult(null, "Empty response from $modelId")
                } else {
                    val errMsg = runCatching {
                        JSONObject(rawBody).optJSONObject("error")?.optString("message")
                    }.getOrNull()
                    val cleanErr = errMsg?.takeIf { it.isNotBlank() } ?: "Gemini API error (${resp.code})"
                    Log.w(TAG, "Direct Gemini REST $modelId failed HTTP ${resp.code}: $cleanErr")
                    val authFailure = resp.code == 401 || resp.code == 403 ||
                        cleanErr.contains("API key not valid", ignoreCase = true)
                    RestGeminiResult(null, cleanErr, isAuthFailure = authFailure)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Direct Gemini REST $modelId exception", e)
            RestGeminiResult(null, e.localizedMessage ?: "Network error contacting Gemini.")
        }
    }

    private fun discoverAvailableGeminiModels(apiKey: String): List<String> {
        return try {
            val req = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models?key=$apiKey")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val json = JSONObject(resp.body?.string().orEmpty())
                val arr = json.optJSONArray("models") ?: return emptyList()
                val candidates = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val fullName = item.optString("name")
                    val modelId = fullName.removePrefix("models/").trim()
                    if (modelId.isBlank()) continue
                    val lower = modelId.lowercase()
                    if ("gemini-2.0" in lower || "gemini-1." in lower ||
                        "embedding" in lower || "imagen" in lower || "veo" in lower || "tts" in lower
                    ) {
                        continue
                    }
                    val methods = item.optJSONArray("supportedGenerationMethods") ?: continue
                    var supportsGenerate = false
                    for (m in 0 until methods.length()) {
                        if (methods.optString(m) == "generateContent") {
                            supportsGenerate = true
                            break
                        }
                    }
                    if (supportsGenerate) {
                        candidates.add(modelId)
                    }
                }
                candidates.sortedByDescending { id ->
                    val l = id.lowercase()
                    var score = 0
                    if ("flash" in l) score += 20
                    if ("lite" in l) score -= 2
                    if ("4" in l) score += 10
                    if ("3.8" in l) score += 9
                    if ("3.5" in l) score += 7
                    if ("2.5" in l) score += 5
                    if ("latest" in l) score += 4
                    score
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Gemini model discovery failed", e)
            emptyList()
        }
    }

    private suspend fun tryGroqTranscribe(
        keys: List<String>,
        wavBytes: ByteArray,
        language: String
    ): String? = withContext(Dispatchers.IO) {
        val langCode = when (language) {
            "Bengali" -> "bn"
            "Hindi" -> "hi"
            "English" -> "en"
            "Spanish" -> "es"
            "French" -> "fr"
            else -> ""
        }
        repeat(keys.size) {
            val key = keys[groqKeyIndex % keys.size]
            groqKeyIndex = (groqKeyIndex + 1) % keys.size
            try {
                val bodyBuilder = MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart(
                        "file",
                        "speech.wav",
                        wavBytes.toRequestBody("audio/wav".toMediaType())
                    )
                    .addFormDataPart("model", "whisper-large-v3-turbo")
                if (langCode.isNotBlank()) {
                    bodyBuilder.addFormDataPart("language", langCode)
                }
                val req = Request.Builder()
                    .url("https://api.groq.com/openai/v1/audio/transcriptions")
                    .addHeader("Authorization", "Bearer $key")
                    .post(bodyBuilder.build())
                    .build()

                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val text = JSONObject(resp.body?.string().orEmpty()).optString("text").trim()
                        if (text.isNotBlank()) return@withContext text
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Groq Whisper failed", e)
            }
        }
        null
    }

    private suspend fun tryGroqChatWithRotation(
        keys: List<String>,
        systemPrompt: String,
        historyMessages: List<ChatMessage>,
        userPrompt: String
    ): String? = withContext(Dispatchers.IO) {
        val messagesJson = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", systemPrompt))
            historyMessages.takeLast(10).forEach { msg ->
                if (msg.text.isNotBlank()) {
                    put(
                        JSONObject()
                            .put("role", if (msg.sender == "assistant") "assistant" else "user")
                            .put("content", msg.text)
                    )
                }
            }
            put(JSONObject().put("role", "user").put("content", userPrompt))
        }

        val bodyJson = JSONObject()
            .put("model", "llama-3.3-70b-versatile")
            .put("messages", messagesJson)
            .put("temperature", 0.7)
            .toString()

        repeat(keys.size) {
            val key = keys[groqKeyIndex % keys.size]
            groqKeyIndex = (groqKeyIndex + 1) % keys.size
            try {
                val req = Request.Builder()
                    .url("https://api.groq.com/openai/v1/chat/completions")
                    .addHeader("Authorization", "Bearer $key")
                    .addHeader("Content-Type", "application/json")
                    .post(bodyJson.toRequestBody("application/json".toMediaType()))
                    .build()

                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val json = JSONObject(resp.body?.string().orEmpty())
                        val content = json.optJSONArray("choices")
                            ?.optJSONObject(0)
                            ?.optJSONObject("message")
                            ?.optString("content")
                        if (!content.isNullOrBlank()) return@withContext content
                    } else if (resp.code == 429) {
                        Log.w(TAG, "Groq key rate-limited (429), rotating to next key.")
                    } else {
                        Log.w(TAG, "Groq HTTP ${resp.code}, falling back.")
                        return@withContext null
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Groq request failed, falling back", e)
                return@withContext null
            }
        }
        null
    }

    suspend fun generateImageOrSketch(
        prompt: String,
        sourceBitmap: Bitmap?
    ): Bitmap? = withTimeout(IMAGE_TIMEOUT_MS) {
        if (!isFirebaseInitialized()) {
            throw IllegalStateException("Firebase AI is unavailable in this build for image generation.")
        }
        val response = if (sourceBitmap != null) {
            val sketchInstruction = prompt.ifBlank {
                "Transform this photo into an artistic, detailed pencil and ink sketch with clean shading."
            }
            imageModel.generateContent(
                content {
                    image(sourceBitmap)
                    text(sketchInstruction)
                }
            )
        } else {
            imageModel.generateContent(prompt)
        }

        response.candidates.firstOrNull()
            ?.content?.parts
            ?.filterIsInstance<ImagePart>()
            ?.firstOrNull()
            ?.image
    }
}
