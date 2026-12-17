package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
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

class LiaAiRepository {

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private var groqKeyIndex = 0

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
            "Detect the user's language automatically and reply in that same language."
        } else {
            "Always reply in ${config.language} unless the user asks otherwise."
        }

        val modeGuidance = when (mode) {
            "voice" -> "This is a live spoken voice conversation. Speak naturally without markdown tables, bullet clutter, or code blocks."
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
            val userPersona = config.customPersonalityPrompt.trim()
            if (ownerRules.isNotBlank() || userPersona.isNotBlank()) {
                partTwoBuilder.appendLine("[PART 2 — CUSTOM MODE SYSTEM PROMPT]")
                if (ownerRules.isNotBlank()) {
                    partTwoBuilder.appendLine(ownerRules)
                }
                if (userPersona.isNotBlank()) {
                    partTwoBuilder.appendLine("User Custom Style: $userPersona")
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

        // Optional BYOK Groq path for fast typed chat if user saved Groq keys in Connections
        val groqKeyList = localKeys.groqKeys
            .split(",")
            .map { it.trim() }
            .filter { it.startsWith("gsk_") }

        if (mode != "voice" && groqKeyList.isNotEmpty()) {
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

        val (primaryName, primaryThinking) = when (config.voiceModel) {
            "Gemini 3.8 Flash" -> "gemini-3.8-flash" to ThinkingLevel.LOW
            "Gemini 3.5 Flash-Lite" -> "gemini-3.5-flash-lite" to ThinkingLevel.MINIMAL
            "Gemini 4 Argon" -> "gemini-4-argon" to ThinkingLevel.LOW
            else -> "gemini-4-hydrogen" to ThinkingLevel.LOW
        }
        val (fallbackName, fallbackThinking) = if (primaryName == "gemini-3.5-flash-lite") {
            "gemini-4-hydrogen" to ThinkingLevel.LOW
        } else {
            "gemini-3.5-flash-lite" to ThinkingLevel.MINIMAL
        }

        val primary = createTextModel(primaryName, primaryThinking, systemPrompt)
        val fallback = createTextModel(fallbackName, fallbackThinking, systemPrompt)

        val history: List<Content> = historyMessages
            .takeLast(16)
            .filter { it.text.isNotBlank() }
            .map { msg ->
                val role = if (msg.sender == "assistant") "model" else "user"
                content(role) { text(msg.text) }
            }

        return runWithFallback(primary, fallback) { model ->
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
                        Log.w(TAG, "Groq HTTP ${resp.code}, falling back to Firebase AI Logic.")
                        return@withContext null
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Groq request failed, falling back to Firebase AI Logic", e)
                return@withContext null
            }
        }
        null
    }

    suspend fun generateImageOrSketch(
        prompt: String,
        sourceBitmap: Bitmap?
    ): Bitmap? = withTimeout(IMAGE_TIMEOUT_MS) {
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
