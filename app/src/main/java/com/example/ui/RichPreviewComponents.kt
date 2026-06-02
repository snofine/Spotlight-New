package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Locale
import androidx.compose.ui.unit.sp
import com.example.model.RichPreviewData

@Composable
fun RichWeatherCard(
    weather: RichPreviewData.Weather,
    isDarkTheme: Boolean
) {
    // Elegant Material gradients according to weather conditions
    val brush = when (weather.iconType) {
        "sun" -> {
            if (isDarkTheme) Brush.linearGradient(listOf(Color(0xFF45220A), Color(0xFF1E1510)))
            else Brush.linearGradient(listOf(Color(0xFFFFF7ED), Color(0xFFFFEDD5)))
        }
        "rain" -> {
            if (isDarkTheme) Brush.linearGradient(listOf(Color(0xFF132B4F), Color(0xFF0D172A)))
            else Brush.linearGradient(listOf(Color(0xFFEFF6FF), Color(0xFFDBEAFE)))
        }
        "snow" -> {
            if (isDarkTheme) Brush.linearGradient(listOf(Color(0xFF0F324D), Color(0xFF0B141D)))
            else Brush.linearGradient(listOf(Color(0xFFF0F9FF), Color(0xFFE0F2FE)))
        }
        "thunder" -> {
            if (isDarkTheme) Brush.linearGradient(listOf(Color(0xFF2E1065), Color(0xFF120626)))
            else Brush.linearGradient(listOf(Color(0xFFFAF5FF), Color(0xFFF3E8FF)))
        }
        else -> { // cloud
            if (isDarkTheme) Brush.linearGradient(listOf(Color(0xFF1E293B), Color(0xFF0F172A)))
            else Brush.linearGradient(listOf(Color(0xFFF8FAFC), Color(0xFFF1F5F9)))
        }
    }

    val textColor = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val secondaryTextColor = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF475569)
    val borderColor = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp)),
        border = BorderStroke(1.dp, borderColor),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Column(
            modifier = Modifier
                .background(brush)
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            // Header Location
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Place,
                        contentDescription = "Place",
                        tint = Color(0xFF4F46E5),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = weather.location,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isDarkTheme) Color(0x33FFFFFF) else Color(0x1A4F46E5))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "LIVE WEATHER",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF4F46E5),
                        letterSpacing = 0.5.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Body Metrics Section (Asymmetric layout)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Large Temperature
                Text(
                    text = weather.temp,
                    fontSize = 58.sp,
                    fontWeight = FontWeight.Black,
                    color = textColor,
                    letterSpacing = (-2).sp,
                    modifier = Modifier.alignByBaseline()
                )

                Spacer(modifier = Modifier.width(16.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .alignByBaseline()
                ) {
                    Text(
                        text = weather.condition,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textColor
                    )
                    Text(
                        text = "Hi: ${weather.tempMax}  •  Lo: ${weather.tempMin}",
                        fontSize = 12.sp,
                        color = secondaryTextColor
                    )
                }

                // Main Weather Icon Action Node
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(if (isDarkTheme) Color(0x22FFFFFF) else Color(0xFFEFF6FF))
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val icon = when (weather.iconType) {
                        "sun" -> Icons.Default.WbSunny
                        "rain" -> Icons.Default.WaterDrop
                        "snow" -> Icons.Default.AcUnit
                        "thunder" -> Icons.Default.Bolt
                        else -> Icons.Default.Cloud
                    }
                    val iconColor = when (weather.iconType) {
                        "sun" -> Color(0xFFF59E0B)
                        "rain" -> Color(0xFF3B82F6)
                        "snow" -> Color(0xFF0EA5E9)
                        "thunder" -> Color(0xFFA855F7)
                        else -> Color(0xFF64748B)
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = "Weather Icon",
                        tint = iconColor,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Climate Highlights Sub-grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Humidity Sub-card
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isDarkTheme) Color(0x19FFFFFF) else Color(0x0C4F46E5))
                        .padding(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.WaterDrop,
                            contentDescription = "Humidity",
                            tint = Color(0xFF3B82F6),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(text = "HUMIDITY", fontSize = 8.sp, color = secondaryTextColor, fontWeight = FontWeight.Bold)
                            Text(text = weather.humidity, fontSize = 12.sp, color = textColor, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                // Wind Sub-card
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isDarkTheme) Color(0x19FFFFFF) else Color(0x0C4F46E5))
                        .padding(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Air,
                            contentDescription = "Wind",
                            tint = Color(0xFF10B981),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(text = "WIND", fontSize = 8.sp, color = secondaryTextColor, fontWeight = FontWeight.Bold)
                            Text(text = weather.windSpeed, fontSize = 12.sp, color = textColor, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            if (weather.hourlyForecast.isNotEmpty()) {
                Spacer(modifier = Modifier.height(18.dp))
                HorizontalDivider(color = borderColor, thickness = 0.5.dp)
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "HOURLY FORECAST / ПРОГНОЗ ПО ЧАСАМ",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = secondaryTextColor,
                    letterSpacing = 0.5.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                // Horizontal scrollable hourly forecast
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    for (item in weather.hourlyForecast) {
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isDarkTheme) Color(0x12FFFFFF) else Color(0xFFFFFFFF))
                                .padding(vertical = 8.dp, horizontal = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(text = item.time, fontSize = 11.sp, color = secondaryTextColor)
                            Spacer(modifier = Modifier.height(4.dp))
                            val hIcon = when (item.iconType) {
                                "sun" -> Icons.Default.WbSunny
                                "rain" -> Icons.Default.WaterDrop
                                "snow" -> Icons.Default.AcUnit
                                "thunder" -> Icons.Default.Bolt
                                else -> Icons.Default.Cloud
                            }
                            val hColor = when (item.iconType) {
                                "sun" -> Color(0xFFF59E0B)
                                "rain" -> Color(0xFF3B82F6)
                                "snow" -> Color(0xFF0EA5E9)
                                "thunder" -> Color(0xFFA855F7)
                                else -> Color(0xFF64748B)
                            }
                            Icon(
                                imageVector = hIcon,
                                contentDescription = null,
                                tint = hColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(text = item.temp, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = textColor)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RichCurrencyCard(
    currency: RichPreviewData.Currency,
    isDarkTheme: Boolean
) {
    val textColor = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val secondaryTextColor = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF475569)
    val cardBg = if (isDarkTheme) Color(0xFF1E293B) else Color(0xFFF8FAFC)
    val borderColor = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)

    val gradient = if (isDarkTheme) {
        Brush.linearGradient(listOf(Color(0xFF0F172A), Color(0xFF1E293B)))
    } else {
        Brush.linearGradient(listOf(Color(0xFFEFF6FF), Color(0xFFFFFFFF)))
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp)),
        border = BorderStroke(1.dp, borderColor),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Column(
            modifier = Modifier
                .background(gradient)
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CurrencyExchange,
                        contentDescription = "Exchange",
                        tint = Color(0xFF4F46E5),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Currency Exchange Rates",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isDarkTheme) Color(0x33FFFFFF) else Color(0x1A4F46E5))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "LIVE RATES",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF4F46E5),
                        letterSpacing = 0.5.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Highlight conversion calculator
            if (currency.conversionResult != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isDarkTheme) Color(0x19FFFFFF) else Color(0x0C4F46E5))
                        .padding(16.dp)
                ) {
                    Column {
                        Text(
                            text = "CONVERSION RESULT / РЕЗУЛЬТАТ КОНВЕРТАЦИИ",
                            fontSize = 9.sp,
                            color = secondaryTextColor,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = currency.conversionResult,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF4F46E5)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
            }

            // Standard Rate Listings
            Text(
                text = "RATES RELATIVE TO 1 ${currency.baseCurrency} / ПО ОТНОШЕНИЮ К 1 ${currency.baseCurrency}",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = secondaryTextColor,
                letterSpacing = 0.5.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (rate in currency.rates) {
                    if (rate.code == currency.baseCurrency) continue

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isDarkTheme) Color(0x12FFFFFF) else Color(0xFFF1F5F9))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = rate.code,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = rate.label,
                                fontSize = 11.sp,
                                color = secondaryTextColor
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = String.format(Locale.US, "%.4f", rate.value),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Black,
                                color = textColor
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = if (rate.value >= 1.0) Icons.Default.TrendingUp else Icons.Default.TrendingDown,
                                contentDescription = null,
                                tint = if (rate.value >= 1.0) Color(0xFF10B981) else Color(0xFFEF4444),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
