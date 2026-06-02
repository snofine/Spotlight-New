package com.example.util

import android.util.Log
import android.util.LruCache
import com.example.BuildConfig
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object GeminiClient {
    private const val TAG = "GeminiClient"
    private const val MODEL = "gemini-3.5-flash"
    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"

    // Ultra-fast in-memory cache for up to 100 recent AI answers using standard LinkedHashMap
    private val answerCache = LinkedHashMap<String, String>(100, 0.75f, true)

    fun isCached(query: String): Boolean {
        val trimmedQuery = query.trim().lowercase()
        return synchronized(answerCache) {
            answerCache.containsKey(trimmedQuery)
        }
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .writeTimeout(6, TimeUnit.SECONDS)
        .build()

    suspend fun getInstantAnswer(query: String): String? = withContext(Dispatchers.IO) {
        val trimmedQuery = query.trim().lowercase()
        if (trimmedQuery.isEmpty()) return@withContext null

        // Check local cache first for sub-millisecond response
        val cachedAnswer = synchronized(answerCache) { answerCache[trimmedQuery] }
        if (cachedAnswer != null) {
            Log.d(TAG, "Cache hit for query: $trimmedQuery")
            return@withContext cachedAnswer
        }

        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            Log.e(TAG, "Gemini API Key is empty or placeholder!")
            return@withContext null
        }

        val url = "$BASE_URL/$MODEL:generateContent?key=$apiKey"
        
        // Build response request using standard native JSONObject
        val contentJson = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", "You are the Google Instant Web Answer Assistant. Give a short, extremely concise, direct, helpful, and natural answer or instant search summary for the query: \"$query\" (keep it to maximum 2-3 sentences. Do not use Markdown styling like bold double stars (**), headers, or lists. Reply in the same language as the query).")
                        })
                    })
                })
            })
        }

        val body = contentJson.toString().toRequestBody("application/json".toMediaType())
        val request = Request.Builder()
            .url(url)
            .post(body)
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.e(TAG, "Request failed with code: ${response.code}")
                    return@withContext null
                }
                val bodyString = response.body?.string() ?: return@withContext null
                val root = JSONObject(bodyString)
                val candidates = root.optJSONArray("candidates") ?: return@withContext null
                val firstCandidate = candidates.optJSONObject(0) ?: return@withContext null
                val content = firstCandidate.optJSONObject("content") ?: return@withContext null
                val parts = content.optJSONArray("parts") ?: return@withContext null
                val firstPart = parts.optJSONObject(0) ?: return@withContext null
                val responseText = firstPart.optString("text")
                if (responseText.isNotEmpty()) {
                    val finalResult = responseText.trim()
                    // Store successful response in the cache
                    synchronized(answerCache) {
                        if (answerCache.size >= 100) {
                            val oldestKey = answerCache.keys.firstOrNull()
                            if (oldestKey != null) {
                                answerCache.remove(oldestKey)
                            }
                        }
                        answerCache[trimmedQuery] = finalResult
                    }
                    return@withContext finalResult
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed calling Gemini: ${e.message}", e)
        }
        return@withContext null
    }
}
