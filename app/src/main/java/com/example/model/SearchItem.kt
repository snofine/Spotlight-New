package com.example.model

import android.graphics.drawable.Drawable

enum class SearchType {
    APP,
    SETTING,
    CALCULATOR,
    WEB_SEARCH,
    RECENT
}

data class SearchItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val type: SearchType,
    val packageName: String? = null,
    val launchIntentAction: String? = null,
    val launchIntentData: String? = null,
    val mathResult: String? = null,
    val webQuery: String? = null,
    val iconDrawable: Drawable? = null,
    val iconName: String? = null // For system settings or custom actions
)
