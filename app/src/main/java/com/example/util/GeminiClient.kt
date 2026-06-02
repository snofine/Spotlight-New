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

    private fun containsCyrillic(str: String): Boolean {
        return str.any { Character.UnicodeBlock.of(it) == Character.UnicodeBlock.CYRILLIC }
    }

    suspend fun getInstantAnswer(query: String): String? = withContext(Dispatchers.IO) {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty()) return@withContext null

        val cacheKey = trimmedQuery.lowercase()
        // Check local cache first for sub-millisecond response
        val cachedAnswer = synchronized(answerCache) { answerCache[cacheKey] }
        if (cachedAnswer != null) {
            Log.d(TAG, "Cache hit for query: $trimmedQuery")
            return@withContext cachedAnswer
        }

        var result: String? = null

        // Try DuckDuckGo Instant Answer API first
        try {
            val url = "https://api.duckduckgo.com/?q=${java.net.URLEncoder.encode(trimmedQuery, "UTF-8")}&format=json&no_html=1"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val bodyString = response.body?.string()
                    if (!bodyString.isNullOrEmpty()) {
                        val root = JSONObject(bodyString)
                        val abstractText = root.optString("AbstractText", "")
                        if (abstractText.isNotEmpty()) {
                            result = abstractText
                        } else {
                            val answer = root.optString("Answer", "")
                            if (answer.isNotEmpty()) {
                                result = answer
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "DuckDuckGo Instant Answer failed: ${e.message}")
        }

        // If DuckDuckGo didn't return an answer, try Wikipedia OpenSearch API
        if (result == null) {
            try {
                val isRu = containsCyrillic(trimmedQuery)
                val wikiDomain = if (isRu) "ru.wikipedia.org" else "en.wikipedia.org"
                val url = "https://$wikiDomain/w/api.php?action=opensearch&search=${java.net.URLEncoder.encode(trimmedQuery, "UTF-8")}&limit=1&namespace=0&format=json"
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val bodyString = response.body?.string()
                        if (!bodyString.isNullOrEmpty()) {
                            val root = JSONArray(bodyString)
                            // Index 2 contains the snippets array
                            if (root.length() > 2) {
                                val snippets = root.optJSONArray(2)
                                if (snippets != null && snippets.length() > 0) {
                                    val snippet = snippets.optString(0, "")
                                    if (snippet.isNotEmpty() && !snippet.contains("may refer to:") && !snippet.contains("может означать:")) {
                                        result = snippet
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Wikipedia opensearch failed: ${e.message}")
            }
        }

        // Fallback: If both fail, let's look up Google Suggest / Dictionary autocomplete and build a friendly search helper hint
        if (result == null) {
            result = if (containsCyrillic(trimmedQuery)) {
                "Прямые результаты поиска для запроса «$trimmedQuery» доступны ниже. Нажмите для перехода к поиску в Google."
            } else {
                "Direct search results for \"$trimmedQuery\" are available in the list below. Tap to open full Google search."
            }
        }

        val finalResult = result?.trim()
        if (!finalResult.isNullOrEmpty()) {
            synchronized(answerCache) {
                if (answerCache.size >= 100) {
                    val oldestKey = answerCache.keys.firstOrNull()
                    if (oldestKey != null) {
                        answerCache.remove(oldestKey)
                    }
                }
                answerCache[cacheKey] = finalResult
            }
        }
        return@withContext finalResult
    }
}
