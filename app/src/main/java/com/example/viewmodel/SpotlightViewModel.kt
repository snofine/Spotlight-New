package com.example.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.SearchItem
import com.example.model.SearchType
import com.example.util.SearchIndexer
import com.example.util.GeminiClient
import com.example.util.GoogleSuggestClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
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
    val recentSearches: List<String> = emptyList(),
    val aiAnswer: String? = null,
    val isAiLoading: Boolean = false,
    val richPreview: com.example.model.RichPreviewData? = null,
    val isRichLoading: Boolean = false,
    val googleSuggestions: List<String> = emptyList()
)

enum class ThemeMode {
    LIGHT, DARK, SYSTEM
}

enum class DisplayMode {
    FULLSCREEN, ASSISTANT_OVERLAY
}

@OptIn(FlowPreview::class)
class SpotlightViewModel(application: Application) : AndroidViewModel(application) {

    private val sharedPrefs = application.getSharedPreferences("spotlight_prefs", Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(ThemeMode.SYSTEM)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _displayMode = MutableStateFlow(DisplayMode.FULLSCREEN)
    val displayMode: StateFlow<DisplayMode> = _displayMode.asStateFlow()

    private val _defaultCity = MutableStateFlow("London")
    val defaultCity: StateFlow<String> = _defaultCity.asStateFlow()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _recentSearches = MutableStateFlow<List<String>>(emptyList())
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    private val _aiAnswer = MutableStateFlow<String?>(null)
    private val _isAiLoading = MutableStateFlow(false)

    private val _richPreview = MutableStateFlow<com.example.model.RichPreviewData?>(null)
    private val _isRichLoading = MutableStateFlow(false)
    private val _googleSuggestions = MutableStateFlow<List<String>>(emptyList())

    // Combined state for clean material display
    val uiState: StateFlow<SpotlightUiState> = combine(
        _query,
        _recentSearches,
        _aiAnswer,
        _isAiLoading,
        _richPreview,
        _isRichLoading,
        _googleSuggestions
    ) { args ->
        val currentQuery = args[0] as String
        val recent = args[1] as List<String>
        val aiRes = args[2] as String?
        val loading = args[3] as Boolean
        val richRes = args[4] as com.example.model.RichPreviewData?
        val richLoading = args[5] as Boolean
        val suggestions = args[6] as List<String>

        if (currentQuery.trim().isEmpty()) {
            SpotlightUiState(
                query = currentQuery,
                isSearching = false,
                recentSearches = recent,
                aiAnswer = null,
                isAiLoading = false,
                richPreview = null,
                isRichLoading = false,
                googleSuggestions = emptyList()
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
                recentSearches = recent,
                aiAnswer = aiRes,
                isAiLoading = loading,
                richPreview = richRes,
                isRichLoading = richLoading,
                googleSuggestions = suggestions
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SpotlightUiState()
    )

    init {
        // Load persistent settings
        val savedTheme = sharedPrefs.getString("theme_mode", ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
        _themeMode.value = try { ThemeMode.valueOf(savedTheme) } catch (e: Exception) { ThemeMode.SYSTEM }

        val savedDisplay = sharedPrefs.getString("display_mode", DisplayMode.FULLSCREEN.name) ?: DisplayMode.FULLSCREEN.name
        _displayMode.value = try { DisplayMode.valueOf(savedDisplay) } catch (e: Exception) { DisplayMode.FULLSCREEN }

        val savedCity = sharedPrefs.getString("default_city", "London") ?: "London"
        _defaultCity.value = savedCity

        loadRecentSearches()
        viewModelScope.launch(Dispatchers.IO) {
            SearchIndexer.preCacheApps(getApplication())
        }
        
        // Automatic Instant AI search on typing debounce (lowered to 300ms for rapid responses)
        viewModelScope.launch {
            _query
                .debounce(300)
                .collectLatest { currentQuery ->
                    val trimmed = currentQuery.trim()
                    if (trimmed.isEmpty()) {
                        _aiAnswer.value = null
                        _isAiLoading.value = false
                        return@collectLatest
                    }
                    val alreadyCached = GeminiClient.isCached(trimmed)
                    if (!alreadyCached) {
                        _isAiLoading.value = true
                    }
                    _aiAnswer.value = null
                    
                    val answer = GeminiClient.getInstantAnswer(trimmed)
                    _aiAnswer.value = answer
                    _isAiLoading.value = false
                }
        }

        // Automatic Rich Preview lookup with dynamic weather / currency API calls (extremely fast)
        viewModelScope.launch {
            _query
                .debounce(250)
                .collectLatest { currentQuery ->
                    val trimmed = currentQuery.trim()
                    if (trimmed.isEmpty()) {
                        _richPreview.value = null
                        _isRichLoading.value = false
                        return@collectLatest
                    }
                    _isRichLoading.value = true
                    val preview = com.example.util.RichPreviewClient.getRichForecastOrNull(trimmed, defaultCity = _defaultCity.value)
                    _richPreview.value = preview
                    _isRichLoading.value = false
                }
        }

        // Automatic Google Instant Search Suggestion retrieval
        viewModelScope.launch {
            _query
                .debounce(200)
                .collectLatest { currentQuery ->
                    val trimmed = currentQuery.trim()
                    if (trimmed.isEmpty()) {
                        _googleSuggestions.value = emptyList()
                        return@collectLatest
                    }
                    val suggestions = GoogleSuggestClient.getSuggestions(trimmed)
                    _googleSuggestions.value = suggestions
                }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        sharedPrefs.edit().putString("theme_mode", mode.name).apply()
    }

    fun setDisplayMode(mode: DisplayMode) {
        _displayMode.value = mode
        sharedPrefs.edit().putString("display_mode", mode.name).apply()
    }

    fun setDefaultCity(city: String) {
        val trimmed = city.trim()
        val finalCity = if (trimmed.isEmpty()) "London" else trimmed
        _defaultCity.value = finalCity
        sharedPrefs.edit().putString("default_city", finalCity).apply()
    }


    fun onQueryChanged(newQuery: String) {
        _query.value = newQuery
        // Reset state promptly on keystrokes
        _aiAnswer.value = null
        _richPreview.value = null
        val trimmed = newQuery.trim()
        if (trimmed.isEmpty()) {
            _isAiLoading.value = false
        } else {
            // Only set AI loading to true if the result isn't already immediately cached
            _isAiLoading.value = !GeminiClient.isCached(trimmed)
        }
    }

    fun clearQuery() {
        _query.value = ""
        _aiAnswer.value = null
        _isAiLoading.value = false
        _richPreview.value = null
        _isRichLoading.value = false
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
