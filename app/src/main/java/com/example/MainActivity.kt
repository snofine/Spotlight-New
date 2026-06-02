package com.example

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.SearchItem
import com.example.model.SearchType
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.SpotlightUiState
import com.example.viewmodel.SpotlightViewModel
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private val viewModel: SpotlightViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Handle incoming search query requests
        handleIncomingIntent(intent)

        setContent {
            val themeMode by viewModel.themeMode.collectAsState()
            val displayMode by viewModel.displayMode.collectAsState()
            val systemDark = isSystemInDarkTheme()
            val useDark = when (themeMode) {
                com.example.viewmodel.ThemeMode.LIGHT -> false
                com.example.viewmodel.ThemeMode.DARK -> true
                com.example.viewmodel.ThemeMode.SYSTEM -> systemDark
            }

            MyApplicationTheme(darkTheme = useDark) {
                val highDensityBg = if (useDark) Color(0xFF0F172A) else Color(0xFFF3F4F9)

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = if (displayMode == com.example.viewmodel.DisplayMode.ASSISTANT_OVERLAY) Color.Transparent else highDensityBg
                ) {
                    SpotlightSearchScreen(viewModel = viewModel)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val widgetTrigger = intent.getBooleanExtra("from_widget", false)
        val searchQuery = intent.getStringExtra(SearchManager.QUERY) ?: ""

        if (widgetTrigger) {
            viewModel.clearQuery()
        } else if (searchQuery.isNotEmpty()) {
            viewModel.onQueryChanged(searchQuery)
        } else if (intent.action == Intent.ACTION_SEARCH) {
            val queryParam = intent.getStringExtra("query") ?: ""
            if (queryParam.isNotEmpty()) {
                viewModel.onQueryChanged(queryParam)
            }
        }
    }
}

@Composable
fun SpotlightSearchScreen(viewModel: SpotlightViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val rawQuery by viewModel.query.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val displayMode by viewModel.displayMode.collectAsState()
    val context = LocalContext.current

    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var showSettingsDialog by remember { mutableStateOf(false) }

    // Automatically focus when requested from homescreen entry points
    LaunchedEffect(Unit) {
        delay(120)
        if (!showSettingsDialog) {
            try {
                focusRequester.requestFocus()
            } catch (e: Exception) {
                // Safeguard against virtual display focus errors
            }
        }
    }

    if (showSettingsDialog) {
        SettingsDialog(
            viewModel = viewModel,
            currentTheme = themeMode,
            currentDisplay = displayMode,
            onDismiss = { showSettingsDialog = false }
        )
    }

    if (displayMode == com.example.viewmodel.DisplayMode.ASSISTANT_OVERLAY) {
        // Assistant Overlay style
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x990F172A)) // Semi-transparent dark overlay
                .clickable {
                    // Tap on background dismisses / closes app
                    (context as? android.app.Activity)?.finish()
                }
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.82f)
                    .align(Alignment.BottomCenter)
                    .clickable(enabled = false, onClick = {}) // stop clicks propagation
                    .statusBarsPadding()
                    .navigationBarsPadding(),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                ) {
                    // Assistant pill top bar drag indicator
                    Box(
                        modifier = Modifier
                            .padding(vertical = 12.dp)
                            .width(42.dp)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outline)
                            .align(Alignment.CenterHorizontally)
                    )

                    // Header row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AllInclusive,
                                contentDescription = "Spotlight Symbol",
                                tint = Color(0xFF4F46E5),
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Assistant Search",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontFamily = FontFamily.SansSerif
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    showSettingsDialog = true
                                },
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "Settings",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            IconButton(
                                onClick = { (context as? android.app.Activity)?.finish() },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Rounded search bar inside sheet
                    OutlinedTextField(
                        value = rawQuery,
                        onValueChange = { viewModel.onQueryChanged(it) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .testTag("search_text_field"),
                        placeholder = {
                            Text(
                                text = "Search apps, settings, solve math...",
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                fontSize = 15.sp
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search icon",
                                tint = Color(0xFF4F46E5)
                            )
                        },
                        trailingIcon = {
                            if (rawQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { viewModel.clearQuery() },
                                    modifier = Modifier.testTag("clear_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Clear search",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Search
                        ),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                if (rawQuery.isNotEmpty()) {
                                    viewModel.addToRecentSearches(rawQuery)
                                }
                                keyboardController?.hide()
                                focusManager.clearFocus()
                            }
                        ),
                        shape = RoundedCornerShape(20.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFFCBD5E1),
                            unfocusedBorderColor = Color(0xFFE2E8F0),
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                        ),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    AnimatedContent(
                        targetState = uiState.isSearching,
                        transitionSpec = {
                            fadeIn() togetherWith fadeOut()
                        },
                        label = "Spotlight_Assistant_Animation"
                    ) { isSearchingState ->
                        if (!isSearchingState) {
                            HomeScreenDefaultState(
                                recentSearches = uiState.recentSearches,
                                onRecentItemClick = { query ->
                                    viewModel.onQueryChanged(query)
                                },
                                onRemoveRecent = { query ->
                                    viewModel.removeRecentSearch(query)
                                },
                                onClearAll = {
                                    viewModel.clearAllRecent()
                                }
                            )
                        } else {
                            SearchResultsLayout(
                                uiState = uiState,
                                onItemClicked = { item ->
                                    viewModel.addToRecentSearches(rawQuery)
                                    performAction(context, item, { updatedText ->
                                        viewModel.onQueryChanged(updatedText)
                                    })
                                },
                                onQueryChanged = { query ->
                                    viewModel.onQueryChanged(query)
                                }
                            )
                        }
                    }
                }
            }
        }
    } else {
        // Full screen style
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            containerColor = Color.Transparent
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(modifier = Modifier.height(16.dp))

                // Main Brand Title
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AllInclusive,
                            contentDescription = "Spotlight Symbol",
                            tint = Color(0xFF4F46E5),
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Spotlight",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontFamily = FontFamily.SansSerif
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                                showSettingsDialog = true
                            },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Settings",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(if (uiState.isSearching) Color(0xFF10B981) else Color(0xFF94A3B8))
                        )
                    }
                }

                // Input Spotlight rounded text field
                OutlinedTextField(
                    value = rawQuery,
                    onValueChange = { viewModel.onQueryChanged(it) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .testTag("search_text_field"),
                    placeholder = {
                        Text(
                            text = "Search apps, settings, solve math...",
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            fontSize = 16.sp
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search icon",
                            tint = Color(0xFF4F46E5)
                        )
                    },
                    trailingIcon = {
                        if (rawQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { viewModel.clearQuery() },
                                modifier = Modifier.testTag("clear_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Clear search",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Search
                    ),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            if (rawQuery.isNotEmpty()) {
                                viewModel.addToRecentSearches(rawQuery)
                            }
                            keyboardController?.hide()
                            focusManager.clearFocus()
                        }
                    ),
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFFCBD5E1),
                        unfocusedBorderColor = Color(0xFFE2E8F0),
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                    ),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(16.dp))

                AnimatedContent(
                    targetState = uiState.isSearching,
                    transitionSpec = {
                        fadeIn() togetherWith fadeOut()
                    },
                    label = "Spotlight_Main_Animation_View"
                ) { isSearchingState ->
                    if (!isSearchingState) {
                        HomeScreenDefaultState(
                            recentSearches = uiState.recentSearches,
                            onRecentItemClick = { query ->
                                viewModel.onQueryChanged(query)
                            },
                            onRemoveRecent = { query ->
                                viewModel.removeRecentSearch(query)
                            },
                            onClearAll = {
                                viewModel.clearAllRecent()
                            }
                        )
                    } else {
                        SearchResultsLayout(
                            uiState = uiState,
                            onItemClicked = { item ->
                                viewModel.addToRecentSearches(rawQuery)
                                performAction(context, item, { updatedText ->
                                    viewModel.onQueryChanged(updatedText)
                                })
                            },
                            onQueryChanged = { query ->
                                viewModel.onQueryChanged(query)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HomeScreenDefaultState(
    recentSearches: List<String>,
    onRecentItemClick: (String) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onClearAll: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White)
                    .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Text(
                    text = "Spotlight Shortcuts",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF4F46E5) // Indigo-600
                )
                Spacer(modifier = Modifier.height(12.dp))
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ShortcutBadge(
                        title = "Wifi Settings",
                        icon = Icons.Default.Wifi,
                        onClick = { onRecentItemClick("wifi") }
                    )
                    ShortcutBadge(
                        title = "Power Options",
                        icon = Icons.Default.BatteryChargingFull,
                        onClick = { onRecentItemClick("battery") }
                    )
                    ShortcutBadge(
                        title = "Storage Info",
                        icon = Icons.Default.Storage,
                        onClick = { onRecentItemClick("storage") }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "💡 Type mathematical values like \"25 * (8 + 9) ^ 2\" to evaluate in real-time!",
                    fontSize = 12.sp,
                    color = Color(0xFF64748B) // Slate 500
                )
            }
        }

        if (recentSearches.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "RECENT INQUIRIES",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF64748B), // Slate 500
                        letterSpacing = 1.sp
                    )
                    TextButton(
                        onClick = onClearAll,
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text(
                            text = "Clear All",
                            fontSize = 12.sp,
                            color = Color(0xFFEF4444) // Red 500
                        )
                    }
                }
            }

            items(recentSearches) { query ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onRecentItemClick(query) }
                        .padding(vertical = 12.dp, horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = "Search history",
                            tint = Color(0xFF94A3B8), // Slate 400
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = query,
                            color = Color(0xFF1E293B), // Slate 800
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { onRemoveRecent(query) },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Delete item",
                            tint = Color(0xFFEF4444), // Red 500
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                HorizontalDivider(color = Color(0xFFE2E8F0), thickness = 1.dp) // Slate 200
            }
        } else {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Empty icon",
                        tint = Color(0xFFCBD5E1), // Slate 300
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Any Index, One Input",
                        color = Color(0xFF64748B), // Slate 500
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Type search terms above and enjoy",
                        color = Color(0xFF94A3B8), // Slate 400
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
fun ShortcutBadge(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    AssistChip(
        onClick = onClick,
        label = { Text(title, color = Color(0xFF334155), fontSize = 12.sp) },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color(0xFF4F46E5), // Indigo-600
                modifier = Modifier.size(16.dp)
            )
        },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = Color(0xFFF1F5F9) // Slate 100
        ),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)) // Slate 200
    )
}

@Composable
fun SearchResultsLayout(
    uiState: SpotlightUiState,
    onItemClicked: (SearchItem) -> Unit,
    onQueryChanged: (String) -> Unit
) {
    val totalMatches = uiState.apps.size + uiState.settings.size + (if (uiState.mathResult != null) 1 else 0)
    val isDark = isSystemInDarkTheme()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        // 0. Rich structured previews (Weather / Currency / rates)
        if (uiState.isRichLoading) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Start
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = Color(0xFF4F46E5),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Resolving structured search results...",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (uiState.richPreview != null) {
            item {
                when (val preview = uiState.richPreview) {
                    is com.example.model.RichPreviewData.Weather -> {
                        com.example.ui.RichWeatherCard(weather = preview, isDarkTheme = isDark)
                    }
                    is com.example.model.RichPreviewData.Currency -> {
                        com.example.ui.RichCurrencyCard(currency = preview, isDarkTheme = isDark)
                    }
                    else -> {}
                }
            }
        }

        // 1. Math solver row
        if (uiState.mathResult != null) {
            item {
                Text(
                    text = "MATHEMATICS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF4F46E5), // Indigo-600
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(bottom = 4.dp)
                )

                Card(
                    onClick = { onItemClicked(uiState.mathResult) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("math_result_card"),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFEADDFF)), // High Density Light Violet Background
                    border = BorderStroke(1.dp, Color(0xFFD3C5FD)),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Calculation Result",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF21005D),
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = uiState.mathResult.title,
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF21005D) // Intense dark violet
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Formula result. Click to copy and chain calculations",
                                fontSize = 13.sp,
                                color = Color(0xFF49454F)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF21005D))
                                .padding(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Calculate,
                                contentDescription = "Calculator icon",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2. Apps launch row
        if (uiState.apps.isNotEmpty()) {
            item {
                Text(
                    text = "APPLICATIONS (${uiState.apps.size})",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF64748B), // Slate 500
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }

            items(uiState.apps) { app ->
                AppResultRow(app = app, onClick = { onItemClicked(app) })
            }
        }

        // 3. Settings shortcut row
        if (uiState.settings.isNotEmpty()) {
            item {
                Text(
                    text = "SYSTEM SETTINGS (${uiState.settings.size})",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF64748B), // Slate 500
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }

            items(uiState.settings) { setting ->
                SettingsResultRow(setting = setting, onClick = { onItemClicked(setting) })
            }
        }

        // 3.5. Google Instant Answer (AI assistance)
        if (uiState.webSearch != null) {
            item {
                Text(
                    text = "GOOGLE INSTANT ANSWER",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF4F46E5), // Indigo-600
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(bottom = 4.dp)
                )

                Card(
                    onClick = {
                        uiState.webSearch.let { onItemClicked(it) }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("google_instant_answer_card"),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFFF8FAFC) // Slate 50
                    ),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)), // Slate 200 border
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color(0xFFE0E7FF)) // Light Indigo Accent
                                    .padding(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = "Instant icon",
                                    tint = Color(0xFF4F46E5),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Assistant Search Summary",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF312E81) // Dark Indigo
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            if (uiState.isAiLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = Color(0xFF4F46E5),
                                    strokeWidth = 2.dp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (uiState.isAiLoading && uiState.aiAnswer == null) {
                            Text(
                                text = "Searching & synthesizing web answer...",
                                fontSize = 14.sp,
                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                color = Color(0xFF64748B) // Slate 500
                            )
                        } else if (uiState.aiAnswer != null) {
                            Text(
                                text = uiState.aiAnswer,
                                fontSize = 15.sp,
                                color = Color(0xFF1E293B), // Slate 800
                                lineHeight = 20.sp
                            )
                        } else {
                            Text(
                                text = "Instant AI summaries are powered by Gemini. To enable, ensure a valid key is set in AI Studio Secrets or check connection. Tap icon below to search Google.",
                                fontSize = 13.sp,
                                color = Color(0xFF64748B), // Slate 500
                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.OpenInNew,
                                contentDescription = "Open",
                                tint = Color(0xFF4F46E5),
                                modifier = Modifier.size(14.dp)
                              )
                              Spacer(modifier = Modifier.width(4.dp))
                              Text(
                                  text = "Interactive link: Tap to open full Google search",
                                  fontSize = 11.sp,
                                  color = Color(0xFF4F46E5),
                                  fontWeight = FontWeight.Medium
                              )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }

        // 3.8. Google Instant Search Suggestions (live predictive completion)
        if (uiState.googleSuggestions.isNotEmpty()) {
            item {
                Text(
                    text = "GOOGLE INSTANT WEB SUGGESTIONS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0284C7), // Light Blue 600
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(bottom = 4.dp)
                )

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column {
                        uiState.googleSuggestions.forEachIndexed { index, suggestion ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onQueryChanged(suggestion)
                                    }
                                    .padding(vertical = 12.dp, horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Suggestion",
                                    tint = Color(0xFF94A3B8), // slate 400
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = suggestion,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Fill suggestion",
                                    tint = Color(0xFF94A3B8),
                                    modifier = Modifier.size(14.dp)
                                )
                            }

                            if (index < uiState.googleSuggestions.size - 1) {
                                HorizontalDivider(
                                    color = Color(0xFFF1F5F9),
                                    thickness = 1.dp,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }

        // 4. Web browser query
        if (uiState.webSearch != null) {
            item {
                Text(
                    text = "GLOBAL WEB SEARCH",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF64748B), // Slate 500
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(bottom = 4.dp)
                )

                WebSearchResultRow(webSearch = uiState.webSearch, onClick = { onItemClicked(uiState.webSearch) })
            }
        }

        if (totalMatches == 0 && uiState.webSearch == null) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "None",
                        tint = Color(0xFFCBD5E1), // Slate 300
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "No direct settings or launcher apps matching.",
                        color = Color(0xFF1E293B), // Slate 800
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Click below to trigger online lookup.",
                        color = Color(0xFF64748B), // Slate 500
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
fun AppResultRow(
    app: SearchItem,
    onClick: () -> Unit
) {
    val localPainter = rememberDrawablePainter(app.iconDrawable)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(16.dp)) // Slate 200 light border
            .clickable { onClick() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFFF1F5F9)), // Slate 100
            contentAlignment = Alignment.Center
        ) {
            if (localPainter != null) {
                Image(
                    painter = localPainter,
                    contentDescription = null,
                    modifier = Modifier.size(32.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Apps,
                    contentDescription = null,
                    tint = Color(0xFF4F46E5), // Indigo 600
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = app.title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1E293B), // Slate 800
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = app.subtitle,
                fontSize = 12.sp,
                color = Color(0xFF64748B), // Slate 500
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = "Launcher action",
            tint = Color(0xFF94A3B8), // Slate 400
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun SettingsResultRow(
    setting: SearchItem,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(16.dp)) // Slate 200 light border
            .clickable { onClick() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFFE0F2FE)), // Light Blue 100
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = getSettingsIcon(setting.iconName),
                contentDescription = null,
                tint = Color(0xFF0284C7), // Blue 600
                modifier = Modifier.size(24.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = setting.title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1E293B), // Slate 800
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = setting.subtitle,
                fontSize = 12.sp,
                color = Color(0xFF64748B), // Slate 500
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = "Invoke",
            tint = Color(0xFF94A3B8), // Slate 400
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun WebSearchResultRow(
    webSearch: SearchItem,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(16.dp)) // Slate 200 light border
            .clickable { onClick() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Color(0xFFEEF2F6)), // Light Slate
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Language,
                contentDescription = null,
                tint = Color(0xFF4F46E5), // Indigo 600
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = webSearch.title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1E293B) // Slate 800
            )
            Text(
                text = webSearch.subtitle,
                fontSize = 12.sp,
                color = Color(0xFF64748B), // Slate 500
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = "Search details",
            tint = Color(0xFF4F46E5), // Indigo 600
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun rememberDrawablePainter(drawable: Drawable?): Painter? {
    if (drawable == null) return null
    return remember(drawable) {
        val bitmap = Bitmap.createBitmap(
            drawable.intrinsicWidth.coerceAtLeast(1),
            drawable.intrinsicHeight.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        BitmapPainter(bitmap.asImageBitmap())
    }
}

@Composable
fun getSettingsIcon(iconName: String?): ImageVector {
    return when (iconName) {
        "wifi" -> Icons.Default.Wifi
        "bluetooth" -> Icons.Default.Bluetooth
        "display" -> Icons.Default.Tv
        "battery" -> Icons.Default.BatteryChargingFull
        "apps" -> Icons.Default.Apps
        "storage" -> Icons.Default.Storage
        "location" -> Icons.Default.LocationOn
        "accessibility" -> Icons.Default.AccessibilityNew
        "time" -> Icons.Default.AccessTime
        "developer" -> Icons.Default.DeveloperMode
        else -> Icons.Default.Settings
    }
}

private fun performAction(
    context: Context,
    item: SearchItem,
    onMathResultChained: (String) -> Unit
) {
    when (item.type) {
        SearchType.APP -> {
            try {
                val pm = context.packageManager
                val launchIntent = pm.getLaunchIntentForPackage(item.packageName ?: "")
                if (launchIntent != null) {
                    context.startActivity(launchIntent)
                } else {
                    Toast.makeText(context, "Cannot open package", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
        SearchType.SETTING -> {
            try {
                val intent = Intent(item.launchIntentAction).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
            } catch (e: Exception) {
                try {
                    val intentFallback = Intent(android.provider.Settings.ACTION_SETTINGS).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    context.startActivity(intentFallback)
                } catch (ex: Exception) {
                    Toast.makeText(context, "Settings section not available", Toast.LENGTH_SHORT).show()
                }
            }
        }
        SearchType.CALCULATOR -> {
            try {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                val clip = android.content.ClipData.newPlainText("Spotlight Calculation Results", item.mathResult)
                clipboard.setPrimaryClip(clip)
                Toast.makeText(context, "Copied to clipboard / Скопировано!", Toast.LENGTH_SHORT).show()
                onMathResultChained(item.mathResult ?: "")
            } catch (e: Exception) {
                Toast.makeText(context, "Clipboard failed", Toast.LENGTH_SHORT).show()
            }
        }
        SearchType.WEB_SEARCH -> {
            try {
                val url = "https://www.google.com/search?q=" + Uri.encode(item.webQuery ?: "")
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
            } catch (e: Exception) {
                Toast.makeText(context, "Browser not found", Toast.LENGTH_SHORT).show()
            }
        }
        else -> {}
    }
}

@Composable
fun SettingsDialog(
    viewModel: SpotlightViewModel,
    currentTheme: com.example.viewmodel.ThemeMode,
    currentDisplay: com.example.viewmodel.DisplayMode,
    onDismiss: () -> Unit
) {
    val defaultCity by viewModel.defaultCity.collectAsState()
    var cityInput by remember { mutableStateOf(defaultCity) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = null,
                    tint = Color(0xFF4F46E5),
                    modifier = Modifier.padding(end = 8.dp)
                )
                Text(
                    text = "Spotlight Settings",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Section 1: Themes
                Column {
                    Text(
                        text = "VISUAL THEME / ОФОРМЛЕНИЕ",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF64748B),
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ThemeOptionRow(
                            title = "System Default / Системная",
                            selected = currentTheme == com.example.viewmodel.ThemeMode.SYSTEM,
                            onClick = { viewModel.setThemeMode(com.example.viewmodel.ThemeMode.SYSTEM) }
                        )
                        ThemeOptionRow(
                            title = "Light Theme / Светлая",
                            selected = currentTheme == com.example.viewmodel.ThemeMode.LIGHT,
                            onClick = { viewModel.setThemeMode(com.example.viewmodel.ThemeMode.LIGHT) }
                        )
                        ThemeOptionRow(
                            title = "Dark Theme / Темная",
                            selected = currentTheme == com.example.viewmodel.ThemeMode.DARK,
                            onClick = { viewModel.setThemeMode(com.example.viewmodel.ThemeMode.DARK) }
                        )
                    }
                }

                HorizontalDivider(color = Color(0xFFE2E8F0), thickness = 1.dp)

                // Section 2: Display Modes
                Column {
                    Text(
                        text = "WORK MODE / РЕЖИМ РАБОТЫ",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF64748B),
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        DisplayOptionRow(
                            title = "Full Screen / Полноэкранный",
                            description = "Standard search engine covering the screen / Обычный полноэкранный вид.",
                            selected = currentDisplay == com.example.viewmodel.DisplayMode.FULLSCREEN,
                            onClick = { viewModel.setDisplayMode(com.example.viewmodel.DisplayMode.FULLSCREEN) }
                        )
                        DisplayOptionRow(
                            title = "Google Assistant Overlay / Снизу экрана",
                            description = "Slick bottom drawer that pops up without covering previous app content / Поднимающаяся панель снизу ассистента.",
                            selected = currentDisplay == com.example.viewmodel.DisplayMode.ASSISTANT_OVERLAY,
                            onClick = { viewModel.setDisplayMode(com.example.viewmodel.DisplayMode.ASSISTANT_OVERLAY) }
                        )
                    }
                }

                HorizontalDivider(color = Color(0xFFE2E8F0), thickness = 1.dp)

                // Section 3: Default Home Weather City
                Column {
                    Text(
                        text = "DEFAULT HOME CITY / ГОРОД ПО УМОЛЧАНИЮ",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF64748B),
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = cityInput,
                        onValueChange = {
                            cityInput = it
                            viewModel.setDefaultCity(it)
                        },
                        placeholder = { Text("e.g. London / Moscow / Paris") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedBorderColor = Color(0xFF4F46E5),
                            unfocusedBorderColor = Color(0xFFE2E8F0),
                            cursorColor = Color(0xFF4F46E5)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Place,
                                contentDescription = null,
                                tint = Color(0xFF64748B),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Used automatically when you query \"weather\" without specifying a city / Начнет показываться сразу, если написать погода.",
                        fontSize = 10.sp,
                        color = Color(0xFF64748B),
                        lineHeight = 13.sp
                    )
                }

                HorizontalDivider(color = Color(0xFFE2E8F0), thickness = 1.dp)

                // Performance optimization section indicator
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFFEFF6FF))
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = Color(0xFF2563EB),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Pre-computed search filters active. Zero layout overhead and ultra-fast keystroke lookup.",
                        fontSize = 11.sp,
                        color = Color(0xFF1E40AF),
                        lineHeight = 14.sp
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Dismiss / Готово", color = Color(0xFF4F46E5), fontWeight = FontWeight.Bold)
            }
        },
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface
    )
}

@Composable
fun ThemeOptionRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(selectedColor = Color(0xFF4F46E5))
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = title, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun DisplayOptionRow(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(selectedColor = Color(0xFF4F46E5)),
            modifier = Modifier.padding(top = 2.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(text = title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = description, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 16.sp)
        }
    }
}
