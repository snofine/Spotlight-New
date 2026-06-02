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

        val candidates = mutableListOf<String>()

        // 1. Fetch from DuckDuckGo Instant Answer API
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
                            candidates.add(abstractText)
                        }
                        val answer = root.optString("Answer", "")
                        if (answer.isNotEmpty()) {
                            candidates.add(answer)
                        }
                        // Add related topics for wider popular coverage
                        val related = root.optJSONArray("RelatedTopics")
                        if (related != null) {
                            for (i in 0 until minOf(related.length(), 4)) {
                                val obj = related.optJSONObject(i)
                                if (obj != null) {
                                    val text = obj.optString("Text", "")
                                    if (text.isNotEmpty()) {
                                        candidates.add(text)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } catch (e: java.lang.Exception) {
            Log.e(TAG, "DuckDuckGo Instant Answer failed: ${e.message}")
        }

        // 2. Fetch from Wikipedia OpenSearch API (up to 5 results for higher popularity resolution)
        try {
            val isRu = containsCyrillic(trimmedQuery)
            val wikiDomain = if (isRu) "ru.wikipedia.org" else "en.wikipedia.org"
            val url = "https://$wikiDomain/w/api.php?action=opensearch&search=${java.net.URLEncoder.encode(trimmedQuery, "UTF-8")}&limit=5&namespace=0&format=json"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val bodyString = response.body?.string()
                    if (!bodyString.isNullOrEmpty()) {
                        val root = JSONArray(bodyString)
                        if (root.length() > 2) {
                            val snippets = root.optJSONArray(2)
                            if (snippets != null) {
                                for (i in 0 until snippets.length()) {
                                    val snippet = snippets.optString(i, "")
                                    if (snippet.isNotEmpty() && 
                                        !snippet.contains("may refer to:") && 
                                        !snippet.contains("может означать:") &&
                                        !snippet.contains("Redirect page")) {
                                        candidates.add(snippet)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } catch (e: java.lang.Exception) {
            Log.e(TAG, "Wikipedia opensearch failed: ${e.message}")
        }

        // 3. Score candidates to find the "Most Popular" and comprehensive match
        val queryWords = trimmedQuery.lowercase().split(Regex("\\s+"))
            .filter { it.length > 2 && it != "the" && it != "and" && it != "для" && it != "или" }

        var bestCandidate: String? = null
        var maxScore = -100

        for (candidate in candidates) {
            val lowerCandidate = candidate.lowercase()
            var score = 0

            // Word coverage matching
            for (word in queryWords) {
                if (lowerCandidate.contains(word)) {
                    score += 15
                }
            }

            // Length heuristics
            val len = candidate.length
            if (len in 85..350) {
                score += 25
            } else if (len in 30..84) {
                score += 10
            } else if (len < 30) {
                score -= 30
            } else if (len > 500) {
                score -= 10
            }

            // Definitional signal boosts
            if (lowerCandidate.contains(" is ") || lowerCandidate.contains(" was ") || 
                lowerCandidate.contains("— это") || lowerCandidate.contains(" — ")) {
                score += 20
            }

            // Filter penalty for metadata / disambiguations
            if (lowerCandidate.contains("refer to") || lowerCandidate.contains("refer to:") || 
                lowerCandidate.contains("может означать") || lowerCandidate.contains("disambiguation") ||
                lowerCandidate.contains("список значений")) {
                score -= 60
            }

            if (score > maxScore) {
                maxScore = score
                bestCandidate = candidate
            }
        }

        var result: String? = null
        // If we found an outstanding direct answer with popularity score >= 40, use it
        if (bestCandidate != null && maxScore >= 40) {
            result = cleanAndSummarize(bestCandidate)
            Log.d(TAG, "Serving highly verified popular direct result (Score: $maxScore)")
        }

        // 4. Fallback to Google AI Mode (Gemini) for unpopular, niche, or conversational queries
        if (result == null) {
            val apiKey = BuildConfig.GEMINI_API_KEY
            if (apiKey.isNotEmpty() && apiKey != "MY_GEMINI_API_KEY") {
                Log.d(TAG, "Activating Google AI Fallback mode for query: $trimmedQuery")
                try {
                    val url = "$BASE_URL/$MODEL:generateContent?key=$apiKey"
                    val contentJson = JSONObject().apply {
                        put("contents", JSONArray().apply {
                            put(JSONObject().apply {
                                put("parts", JSONArray().apply {
                                    put(JSONObject().apply {
                                        put("text", "Provide an extremely concise, simplified, clear, helpful factual summary for the search question: \"$trimmedQuery\". Maximum 2-3 sentences. No bold asterisks (**), lists, or markdown titles. Reply in the same language as the query.")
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

                    client.newCall(request).execute().use { response ->
                        if (response.isSuccessful) {
                            val bodyString = response.body?.string()
                            if (!bodyString.isNullOrEmpty()) {
                                val root = JSONObject(bodyString)
                                val candidatesArray = root.optJSONArray("candidates")
                                val firstCandidate = candidatesArray?.optJSONObject(0)
                                val content = firstCandidate?.optJSONObject("content")
                                val parts = content?.optJSONArray("parts")
                                val firstPart = parts?.optJSONObject(0)
                                val responseText = firstPart?.optString("text") ?: ""
                                if (responseText.trim().isNotEmpty()) {
                                    result = responseText.trim()
                                    Log.d(TAG, "Successfully solved via free Google AI Fallback mode")
                                }
                            }
                        } else {
                            Log.e(TAG, "Free Gemini API mode request failed with code: ${response.code}")
                        }
                    }
                } catch (e: java.lang.Exception) {
                    Log.e(TAG, "Failed calling free Gemini fallback API: ${e.message}")
                }
            } else {
                Log.e(TAG, "Google AI fallback disabled: API key is not configured or placeholder.")
            }
        }

        // 5. Final scoring fallback: If Google AI fallback also failed or is unavailable, use the best index candidate
        if (result == null && bestCandidate != null && maxScore > 0) {
            result = cleanAndSummarize(bestCandidate)
            Log.d(TAG, "Serving best possible local match (Score: $maxScore) since AI failed.")
        }

        // Fallback: If absolutely both indexing and AI fail, let's build a friendly Google search link invitation
        if (result == null) {
            result = if (containsCyrillic(trimmedQuery)) {
                "Прямые результаты поиска для запроса «$trimmedQuery» доступны ниже. Нажмите для перехода к поиску в Google."
            } else {
                "Direct search results for \"$trimmedQuery\" are available in the list below. Tap to open full Google search."
            }
        }

        val finalResult = result!!.trim()
        if (finalResult.isNotEmpty()) {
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

    private fun cleanAndSummarize(text: String): String {
        // 1. Remove citations [1], brackets, and complex parenthesis contents (e.g. pronunciations/dates)
        var cleaned = text.replace(Regex("\\[\\d+]"), "") 
        cleaned = cleaned.replace(Regex("\\s*\\([^)]*\\)"), "") 
        cleaned = cleaned.replace(Regex("\\s*\\[[^]]*]"), "") 
        cleaned = cleaned.replace(Regex("\\s+"), " ") 

        // 2. Extract first 2-3 sentences max or up to size constraints for perfect visual summary
        val sentences = cleaned.split(Regex("(?<=[.!?])\\s+(?=[A-ZА-Я])"))
        val summaryBuilder = java.lang.StringBuilder()
        var sentenceCount = 0
        for (sentence in sentences) {
            val s = sentence.trim()
            if (s.isEmpty()) continue
            if (summaryBuilder.isNotEmpty()) {
                summaryBuilder.append(" ")
            }
            summaryBuilder.append(s)
            sentenceCount++
            if (sentenceCount >= 3 || summaryBuilder.length >= 260) {
                break
            }
        }

        var result = summaryBuilder.toString().trim()
        if (result.length > 280) {
            result = result.take(277) + "..."
        }
        
        if (result.isNotEmpty() && !result.endsWith(".") && !result.endsWith("!") && !result.endsWith("?")) {
            result += "."
        }
        return result
    }
}
