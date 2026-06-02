package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.model.SearchItem
import com.example.model.SearchType

data class SettingShortcut(
    val id: String,
    val title: String,
    val description: String,
    val action: String,
    val keywords: List<String>,
    val iconName: String
)

object SearchIndexer {

    val settingsShortcuts = listOf(
        SettingShortcut(
            "sys_wifi",
            "Wi-Fi Settings",
            "Manage wireless networks and connections / Настройки Wi-Fi",
            "android.provider.Settings.ACTION_WIFI_SETTINGS",
            listOf("wifi", "wi-fi", "internet", "network", "вайфай", "вай-фай", "интернет", "сеть"),
            "wifi"
        ),
        SettingShortcut(
            "sys_bluetooth",
            "Bluetooth Settings",
            "Pair devices and wireless accessories / Подключение Bluetooth",
            "android.provider.Settings.ACTION_BLUETOOTH_SETTINGS",
            listOf("bluetooth", "blue", "bt", "блютуз", "зуб", "беспроводной"),
            "bluetooth"
        ),
        SettingShortcut(
            "sys_display",
            "Display & Brightness",
            "Adjust brightness, sleep timeout, dark mode / Экран, яркость, темная тема",
            "android.provider.Settings.ACTION_DISPLAY_SETTINGS",
            listOf("display", "brightness", "screen", "dark", "light", "экран", "яркость", "подсветка", "темная", "светлая"),
            "display"
        ),
        SettingShortcut(
            "sys_battery",
            "Battery & Power",
            "Check battery usage and saving state / Аккумулятор, энергосбережение",
            "android.provider.Settings.ACTION_BATTERY_SAVER_SETTINGS",
            listOf("battery", "power", "saver", "charge", "батарея", "заряд", "питание", "энергосбережение"),
            "battery"
        ),
        SettingShortcut(
            "sys_apps",
            "Apps Manager",
            "Manage installed apps and permissions / Диспетчер и права приложений",
            "android.provider.Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS",
            listOf("apps", "applications", "manager", "permissions", "приложения", "менеджер", "права"),
            "apps"
        ),
        SettingShortcut(
            "sys_storage",
            "Storage Details",
            "Check free memory space and clean disk / Память, свободное место, очистка",
            "android.provider.Settings.ACTION_INTERNAL_STORAGE_SETTINGS",
            listOf("storage", "space", "disk", "clean", "memory", "память", "диск", "накопитель", "очистить"),
            "storage"
        ),
        SettingShortcut(
            "sys_location",
            "Location Services",
            "GPS tracking, geography, app geo permissions / Геопозиция, службы GPS",
            "android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS",
            listOf("location", "gps", "map", "geo", "местоположение", "гео", "гпс", "карты"),
            "location"
        ),
        SettingShortcut(
            "sys_accessibility",
            "Accessibility",
            "Screen outline assistance, text size, gestures / Специальные возможности",
            "android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS",
            listOf("accessibility", "talkback", "assist", "специальные", "возможности", "жесты", "озвучка"),
            "accessibility"
        ),
        SettingShortcut(
            "sys_datetime",
            "Date & Time",
            "Set timezone, 24-hour clock, calendar / Настройка даты и времени",
            "android.provider.Settings.ACTION_DATE_SETTINGS",
            listOf("date", "time", "clock", "timezone", "дата", "время", "часы", "пояс"),
            "time"
        ),
        SettingShortcut(
            "sys_developer",
            "Developer Options",
            "USB debugging, GPU layouts, animation scale / Отладка по USB, функции разработчика",
            "android.provider.Settings.ACTION_DEVELOPER_OPTIONS_SETTINGS",
            listOf("developer", "usb", "debug", "adb", "разработчик", "отладка", "юсб"),
            "developer"
        )
    )

    private data class CachedAppItem(
        val item: SearchItem,
        val titleLower: String,
        val pkgLower: String
    )

    private data class CachedSettingItem(
        val item: SearchItem,
        val keywordsLower: List<String>,
        val titleLower: String,
        val descLower: String
    )

    @Volatile
    private var cachedApps: List<SearchItem>? = null

    @Volatile
    private var cachedAppItemsList: List<CachedAppItem>? = null

    private val cachedSettingsItems: List<SearchItem> = settingsShortcuts.map { setting ->
        SearchItem(
            id = setting.id,
            title = setting.title,
            subtitle = setting.description,
            type = SearchType.SETTING,
            launchIntentAction = setting.action,
            iconName = setting.iconName
        )
    }

    private val precomputedSettings: List<CachedSettingItem> = settingsShortcuts.zip(cachedSettingsItems).map { (setting, item) ->
        CachedSettingItem(
            item = item,
            keywordsLower = setting.keywords.map { it.lowercase() },
            titleLower = setting.title.lowercase(),
            descLower = setting.description.lowercase()
        )
    }

    fun preCacheApps(context: Context) {
        if (cachedApps != null) return
        synchronized(this) {
            if (cachedApps != null) return
            try {
                val pm = context.packageManager
                val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                }
                val resolvedInfos = pm.queryIntentActivities(mainIntent, 0)
                
                val items = resolvedInfos.mapNotNull { resolveInfo ->
                    val title = resolveInfo.activityInfo.loadLabel(pm).toString()
                    val pkgName = resolveInfo.activityInfo.packageName
                    val searchItem = SearchItem(
                        id = "app_$pkgName",
                        title = title,
                        subtitle = pkgName,
                        type = SearchType.APP,
                        packageName = pkgName,
                        launchIntentAction = Intent.ACTION_MAIN,
                        iconDrawable = resolveInfo.activityInfo.loadIcon(pm)
                    )
                    CachedAppItem(
                        item = searchItem,
                        titleLower = title.lowercase(),
                        pkgLower = pkgName.lowercase()
                    )
                }.distinctBy { it.item.packageName }
                
                cachedAppItemsList = items
                cachedApps = items.map { it.item }
            } catch (e: Exception) {
                cachedAppItemsList = emptyList()
                cachedApps = emptyList()
            }
        }
    }

    fun searchApps(context: Context, query: String): List<SearchItem> {
        if (query.trim().isEmpty()) return emptyList()
        val filterQuery = query.lowercase().trim()
        
        if (cachedAppItemsList == null) {
            preCacheApps(context)
        }
        
        val appsList = cachedAppItemsList ?: emptyList()
        return appsList.filter { cache ->
            cache.titleLower.contains(filterQuery) ||
            cache.pkgLower.contains(filterQuery)
        }.map { it.item }
    }

    fun searchSettings(query: String): List<SearchItem> {
        if (query.trim().isEmpty()) return emptyList()
        val filterQuery = query.lowercase().trim()
        
        return precomputedSettings.filter { cache ->
            cache.titleLower.contains(filterQuery) ||
            cache.descLower.contains(filterQuery) ||
            cache.keywordsLower.any { it.contains(filterQuery) }
        }.map { it.item }
    }

    fun evaluateMathExpression(query: String): SearchItem? {
        val result = MathEvaluator.evaluate(query) ?: return null
        return SearchItem(
            id = "math_res",
            title = result,
            subtitle = "= $result (Click to copy) / Нажмите для копирования",
            type = SearchType.CALCULATOR,
            mathResult = result
        )
    }

    fun getGoogleSearchItem(query: String): SearchItem? {
        if (query.trim().isEmpty()) return null
        return SearchItem(
            id = "web_search",
            title = "Search Google / Поиск в Google",
            subtitle = "Find \"$query\" on the web / Найти в интернете",
            type = SearchType.WEB_SEARCH,
            webQuery = query
        )
    }
}
