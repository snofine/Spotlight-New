package com.example.util

import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.concurrent.TimeUnit

object GoogleSuggestClient {
    private const val TAG = "GoogleSuggestClient"

    private val client = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(3, TimeUnit.SECONDS)
        .writeTimeout(3, TimeUnit.SECONDS)
        .build()

    suspend fun getSuggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()

        try {
            val url = "https://suggestqueries.google.com/complete/search?client=chrome&q=${Uri.encode(trimmed)}"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.e(TAG, "Request failed with code: ${response.code}")
                    return@withContext emptyList()
                }
                val body = response.body?.string() ?: return@withContext emptyList()
                val root = JSONArray(body)
                val suggestionsArray = root.optJSONArray(1) ?: return@withContext emptyList()
                
                val result = mutableListOf<String>()
                val maxSuggestions = 5
                for (i in 0 until minOf(suggestionsArray.length(), maxSuggestions)) {
                    val suggestion = suggestionsArray.optString(i)
                    if (suggestion.isNotEmpty()) {
                        result.add(suggestion)
                    }
                }
                return@withContext result
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to fetch suggestions from Google Suggest API: ${e.message}", e)
        }
        return@withContext emptyList()
    }
}
