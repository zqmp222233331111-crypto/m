package com.example.data

import android.util.Base64
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

private const val TAG = "GeminiVoiceClient"

class GeminiVoiceClient {

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .build()
    }

    @Volatile
    private var cachedTtsModelId: String? = null

    private val previewCache = ConcurrentHashMap<String, ByteArray>()

    suspend fun synthesizeSpeechWav(
        text: String,
        voiceName: String,
        apiKey: String,
        usePreviewCache: Boolean = false
    ): ByteArray? = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val cleanText = text.trim()
        if (cleanKey.isBlank() || cleanText.isBlank()) return@withContext null

        val safeVoice = voiceName.ifBlank { "Kore" }
        val cacheKey = "$safeVoice|${cleanText.hashCode()}"
        if (usePreviewCache) {
            previewCache[cacheKey]?.let { return@withContext it }
        }

        val payload = JSONObject()
            .put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", cleanText)))
                )
            )
            .put(
                "generationConfig",
                JSONObject()
                    .put("responseModalities", JSONArray().put("AUDIO"))
                    .put(
                        "speechConfig",
                        JSONObject().put(
                            "voiceConfig",
                            JSONObject().put(
                                "prebuiltVoiceConfig",
                                JSONObject().put("voiceName", safeVoice)
                            )
                        )
                    )
            )
            .toString()

        val candidates = linkedSetOf<String>().apply {
            cachedTtsModelId?.takeIf { it.isNotBlank() }?.let { add(it) }
            add("gemini-3.8-flash-tts")
            add("gemini-2.5-flash-preview-tts")
            add("gemini-2.5-pro-preview-tts")
        }.toList()

        for (modelId in candidates) {
            val wav = trySynthesizeWithModel(cleanKey, modelId, payload)
            if (wav != null) {
                cachedTtsModelId = modelId
                if (usePreviewCache) previewCache[cacheKey] = wav
                return@withContext wav
            }
            if (cachedTtsModelId == modelId) {
                cachedTtsModelId = null
            }
        }

        // Fallback: auto-discover any active TTS / native audio model on the key
        val discovered = discoverTtsModels(cleanKey).filterNot { it in candidates }
        for (modelId in discovered) {
            val wav = trySynthesizeWithModel(cleanKey, modelId, payload)
            if (wav != null) {
                cachedTtsModelId = modelId
                if (usePreviewCache) previewCache[cacheKey] = wav
                return@withContext wav
            }
        }

        null
    }

    private fun trySynthesizeWithModel(
        apiKey: String,
        modelId: String,
        payload: String
    ): ByteArray? {
        return try {
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent?key=$apiKey"
            val req = Request.Builder()
                .url(url)
                .addHeader("Content-Type", "application/json")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val rawBody = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    Log.w(TAG, "Gemini TTS $modelId failed HTTP ${resp.code}: ${rawBody.take(240)}")
                    return null
                }
                val json = JSONObject(rawBody)
                val parts = json.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?: return null

                for (i in 0 until parts.length()) {
                    val part = parts.optJSONObject(i) ?: continue
                    val inline = part.optJSONObject("inlineData") ?: part.optJSONObject("inline_data") ?: continue
                    val base64 = inline.optString("data")
                    if (base64.isBlank()) continue
                    val mimeType = inline.optString("mimeType").ifBlank { inline.optString("mime_type") }
                    val decoded = Base64.decode(base64, Base64.DEFAULT)
                    if (decoded.isEmpty()) continue
                    return ensurePlayableWav(decoded, mimeType)
                }
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Gemini TTS $modelId exception", e)
            null
        }
    }

    private fun discoverTtsModels(apiKey: String): List<String> {
        return try {
            val req = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models?key=$apiKey")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("models") ?: return emptyList()
                val out = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("name").removePrefix("models/").trim()
                    if (id.contains("tts", ignoreCase = true)) {
                        out.add(id)
                    }
                }
                out.sortedByDescending { id ->
                    var score = 0
                    if ("flash" in id.lowercase()) score += 10
                    if ("3.8" in id) score += 8
                    if ("2.5" in id) score += 4
                    score
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "TTS model discovery failed", e)
            emptyList()
        }
    }

    private fun ensurePlayableWav(audioBytes: ByteArray, mimeType: String): ByteArray {
        // Already RIFF/WAVE container
        if (audioBytes.size >= 12 &&
            audioBytes[0] == 'R'.code.toByte() &&
            audioBytes[1] == 'I'.code.toByte() &&
            audioBytes[2] == 'F'.code.toByte() &&
            audioBytes[3] == 'F'.code.toByte()
        ) {
            return audioBytes
        }

        // Raw PCM (audio/L16;rate=24000 or audio/pcm;rate=24000) -> wrap in 44-byte RIFF/WAVE header
        val rateMatch = Regex("rate=(\\d+)").find(mimeType)
        val sampleRate = rateMatch?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(8000, 48000) ?: 24_000
        val totalDataLen = audioBytes.size + 36
        val byteRate = sampleRate * 2 // 16-bit mono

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
            putInt(audioBytes.size)
        }.array()

        return ByteArray(44 + audioBytes.size).also { wav ->
            System.arraycopy(header, 0, wav, 0, 44)
            System.arraycopy(audioBytes, 0, wav, 44, audioBytes.size)
        }
    }
}
