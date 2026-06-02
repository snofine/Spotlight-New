package com.example.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.SearchItem
import com.example.model.SearchType
import com.example.util.SearchIndexer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SpotlightUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val apps: List<SearchItem> = emptyList(),
    val settings: List<SearchItem> = emptyList(),
    val mathResult: SearchItem? = null,
    val webSearch: SearchItem? = null,
    val recentSearches: List<String> = emptyList()
)

class SpotlightViewModel(application: Application) : AndroidViewModel(application) {

    private val sharedPrefs = application.getSharedPreferences("spotlight_prefs", Context.MODE_PRIVATE)

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _recentSearches = MutableStateFlow<List<String>>(emptyList())
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    // Combined state for clean material display
    val uiState: StateFlow<SpotlightUiState> = combine(
        _query,
        _recentSearches
    ) { currentQuery, recent ->
        if (currentQuery.trim().isEmpty()) {
            SpotlightUiState(
                query = currentQuery,
                isSearching = false,
                recentSearches = recent
            )
        } else {
            // Index synchronously on dispatchers to keep UI snappy
            val appsList = withContext(Dispatchers.IO) {
                SearchIndexer.searchApps(getApplication(), currentQuery)
            }
            val settingsList = SearchIndexer.searchSettings(currentQuery)
            val mathRes = SearchIndexer.evaluateMathExpression(currentQuery)
            val webSearchItem = SearchIndexer.getGoogleSearchItem(currentQuery)

            SpotlightUiState(
                query = currentQuery,
                isSearching = true,
                apps = appsList,
                settings = settingsList,
                mathResult = mathRes,
                webSearch = webSearchItem,
                recentSearches = recent
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SpotlightUiState()
    )

    init {
        loadRecentSearches()
    }

    fun onQueryChanged(newQuery: String) {
        _query.value = newQuery
    }

    fun clearQuery() {
        _query.value = ""
    }

    fun addToRecentSearches(searchQuery: String) {
        if (searchQuery.trim().isEmpty()) return
        val currentList = _recentSearches.value.toMutableList()
        currentList.remove(searchQuery) // Avoid duplicates
        currentList.add(0, searchQuery)
        if (currentList.size > 8) {
            currentList.removeAt(currentList.lastIndex)
        }
        _recentSearches.value = currentList
        saveRecentSearches(currentList)
    }

    fun removeRecentSearch(searchQuery: String) {
        val currentList = _recentSearches.value.toMutableList()
        currentList.remove(searchQuery)
        _recentSearches.value = currentList
        saveRecentSearches(currentList)
    }

    fun clearAllRecent() {
        _recentSearches.value = emptyList()
        saveRecentSearches(emptyList())
    }

    private fun loadRecentSearches() {
        val saved = sharedPrefs.getStringSet("recent_queries", emptySet()) ?: emptySet()
        // Save format can lose order, let's restore it via sequence tracking or simple load
        val orderedList = sharedPrefs.getString("recent_queries_ordered", "")
        if (!orderedList.isNullOrEmpty()) {
            _recentSearches.value = orderedList.split("|||")
        } else if (saved.isNotEmpty()) {
            _recentSearches.value = saved.toList()
        }
    }

    private fun saveRecentSearches(list: List<String>) {
        val orderedString = list.joinToString("|||")
        sharedPrefs.edit()
            .putStringSet("recent_queries", list.toSet())
            .putString("recent_queries_ordered", orderedString)
            .apply()
    }
}
