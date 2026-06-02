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
            MyApplicationTheme {
                val highDensityBg = Color(0xFFF3F4F9)

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = highDensityBg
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
    val context = LocalContext.current

    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    // Automatically focus when requested from homescreen entry points
    LaunchedEffect(Unit) {
        delay(120)
        focusRequester.requestFocus()
    }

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
                        tint = Color(0xFF4F46E5), // Indigo-600
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Spotlight",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1E293B), // Slate 800
                        fontFamily = FontFamily.SansSerif
                    )
                }
                
                // Visual Pulse glowing node
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(if (uiState.isSearching) Color(0xFF10B981) else Color(0xFF94A3B8)) // Green/Slate
                )
            }

            // Input Spotlight rounded text field (Modern High Density style: white, shadowed, slate border)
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
                        color = Color(0xFF64748B), // Slate 500
                        fontSize = 16.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search icon",
                        tint = Color(0xFF4F46E5) // Indigo-600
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
                                tint = Color(0xFF64748B) // Slate 500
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
                    focusedBorderColor = Color(0xFFCBD5E1), // Slate 300
                    unfocusedBorderColor = Color(0xFFE2E8F0), // Slate 200
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedTextColor = Color(0xFF1E293B),
                    unfocusedTextColor = Color(0xFF1E293B)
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
                        }
                    )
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
    onItemClicked: (SearchItem) -> Unit
) {
    val totalMatches = uiState.apps.size + uiState.settings.size + (if (uiState.mathResult != null) 1 else 0)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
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
