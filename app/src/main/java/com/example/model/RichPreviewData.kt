package com.example.model

sealed interface RichPreviewData {
    data class Weather(
        val location: String,
        val temp: String,
        val condition: String,
        val humidity: String,
        val windSpeed: String,
        val iconType: String, // "sun", "cloud", "rain", "snow", "thunder"
        val isDay: Boolean = true,
        val tempMax: String = "",
        val tempMin: String = "",
        val hourlyForecast: List<HourlyForecastItem> = emptyList()
    ) : RichPreviewData

    data class Currency(
        val baseCurrency: String,
        val rates: List<CurrencyRate>,
        val conversionResult: String? = null // e.g. "100 USD = 92.40 EUR"
    ) : RichPreviewData
}

data class HourlyForecastItem(
    val time: String,
    val temp: String,
    val iconType: String
)

data class CurrencyRate(
    val code: String,
    val value: Double,
    val label: String
)
