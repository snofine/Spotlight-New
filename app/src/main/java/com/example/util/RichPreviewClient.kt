package com.example.util

import android.util.Log
import android.util.LruCache
import android.net.Uri
import com.example.model.CurrencyRate
import com.example.model.HourlyForecastItem
import com.example.model.RichPreviewData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

object RichPreviewClient {
    private const val TAG = "RichPreviewClient"

    // Multi-category cache for rich previews using standard LinkedHashMap
    private val weatherCache = LinkedHashMap<String, RichPreviewData.Weather>(50, 0.75f, true)
    private val currencyCache = LinkedHashMap<String, RichPreviewData.Currency>(50, 0.75f, true)

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.SECONDS)
        .build()

    // Flag mapping for visual beauty and high M3 polish
    private val currencyLabels = mapOf(
        "USD" to "US Dollar / Доллар США 🇺🇸",
        "EUR" to "Euro / Евро 🇪🇺",
        "GBP" to "British Pound / Фунт Стерлингов 🇬🇧",
        "RUB" to "Russian Ruble / Российский Рубль 🇷🇺",
        "CNY" to "Chinese Yuan / Китайский Юань 🇨🇳",
        "JPY" to "Japanese Yen / Японская Иена 🇯🇵",
        "CAD" to "Canadian Dollar / Канадский Доллар 🇨🇦",
        "AUD" to "Australian Dollar / Австралийский Доллар 🇦🇺",
        "AED" to "UAE Dirham / Дирхам ОАЭ 🇦🇪"
    )

    suspend fun getRichForecastOrNull(query: String, defaultCity: String = "London"): RichPreviewData? = withContext(Dispatchers.IO) {
        val trimmed = query.trim().lowercase()
        if (trimmed.isEmpty()) return@withContext null

        try {
            // Priority 1: Currency Rates and Conversions
            if (isCurrencyQuery(trimmed)) {
                return@withContext fetchCurrencyData(trimmed)
            }

            // Priority 2: Weather Queries
            if (isWeatherQuery(trimmed)) {
                return@withContext fetchWeatherData(trimmed, defaultCity)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error resolving rich preview", e)
        }
        return@withContext null
    }

    private fun isCurrencyQuery(query: String): Boolean {
        // Match queries like: usb rub, eur cny, conversion, exchange rates, usd to eur, курс валют, gbp, cny
        val keywords = listOf("rate", "currency", "exchange", "usd", "eur", "rub", "gbp", "cny", "jpy", "cad", "aud", "курс", "валют", "доллар", "евро")
        return keywords.any { query.contains(it) }
    }

    private fun isWeatherQuery(query: String): Boolean {
        val keywords = listOf("weather", "forecast", "temp", "wind", "humidity", "погода", "прогноз", "градус", "холодно", "тепло")
        return keywords.any { query.contains(it) }
    }

    private fun fetchCurrencyData(query: String): RichPreviewData.Currency? {
        // Check cache
        val cached = synchronized(currencyCache) { currencyCache[query] }
        if (cached != null) return cached

        try {
            val url = "https://open.er-api.com/v6/latest/USD"
            val request = Request.Builder().url(url).build()
            val response = client.newCall(request).execute()
            if (!response.isSuccessful) return null

            val bodyText = response.body?.string() ?: return null
            val json = JSONObject(bodyText)
            if (json.optString("result") != "success") return null

            val ratesObj = json.getJSONObject("rates")

            // Scan query to detect a conversion: e.g. "100 usd to eur" or "usd rub"
            val tokens = query.split("\\s+".toRegex())
            var amount = 1.0
            var fromCurrency = "USD"
            var toCurrency: String? = null

            // Find first numeric token if exists
            for (token in tokens) {
                val num = token.toDoubleOrNull()
                if (num != null) {
                    amount = num
                    break
                }
            }

            val curCodes = listOf("USD", "EUR", "RUB", "GBP", "CNY", "JPY", "CAD", "AUD", "AED")
            // Find custom from and to currencies
            val foundCurrencies = tokens.map { it.uppercase() }.filter { curCodes.contains(it) }

            if (foundCurrencies.isNotEmpty()) {
                if (foundCurrencies.size >= 2) {
                    fromCurrency = foundCurrencies[0]
                    toCurrency = foundCurrencies[1]
                } else if (foundCurrencies.size == 1 && query.contains("to") || query.contains("к") || query.contains("в")) {
                    toCurrency = foundCurrencies[0]
                } else {
                    toCurrency = foundCurrencies[0]
                }
            }

            // Prepare list of main popular conversion rates
            val targetCodes = listOf("USD", "EUR", "GBP", "RUB", "CNY", "JPY")
            val ratesList = mutableListOf<CurrencyRate>()

            val baseRateValue = ratesObj.optDouble(fromCurrency, 1.0)

            for (code in targetCodes) {
                if (ratesObj.has(code)) {
                    val rawRateUsd = ratesObj.getDouble(code)
                    // Convert relative to requested fromCurrency
                    val rateVal = rawRateUsd / baseRateValue
                    ratesList.add(
                        CurrencyRate(
                            code = code,
                            value = rateVal,
                            label = currencyLabels[code] ?: code
                        )
                    )
                }
            }

            var conversionString: String? = null
            if (toCurrency != null && toCurrency != fromCurrency) {
                val rateFrom = ratesObj.optDouble(fromCurrency, 1.0)
                val rateTo = ratesObj.optDouble(toCurrency, 1.0)
                val conversionValue = amount * (rateTo / rateFrom)
                conversionString = String.format(Locale.US, "%.2f %s = %.2f %s", amount, fromCurrency, conversionValue, toCurrency)
            }

            val currencyResult = RichPreviewData.Currency(
                baseCurrency = fromCurrency,
                rates = ratesList,
                conversionResult = conversionString
            )

            synchronized(currencyCache) {
                if (currencyCache.size >= 50) {
                    val oldestKey = currencyCache.keys.firstOrNull()
                    if (oldestKey != null) {
                        currencyCache.remove(oldestKey)
                    }
                }
                currencyCache[query] = currencyResult
            }
            return currencyResult
        } catch (e: Exception) {
            Log.e(TAG, "Failed to resolve currency conversion endpoint", e)
        }
        return null
    }

    private fun fetchWeatherData(query: String, defaultCity: String): RichPreviewData.Weather? {
        val cacheKey = query + "_" + defaultCity.lowercase()
        val cached = synchronized(weatherCache) { weatherCache[cacheKey] }
        if (cached != null) return cached

        // 1. Resolve city name from query
        var cityName = defaultCity // default
        val stopWords = listOf("weather", "forecast", "temp", "in", "for", "погода", "в", "прогноз")
        val cleanTokens = query.split("\\s+".toRegex()).filter { !stopWords.contains(it.lowercase()) }
        if (cleanTokens.isNotEmpty()) {
            cityName = cleanTokens.joinToString(" ") { it.replaceFirstChar { char -> char.uppercase() } }
        }

        try {
            // Geocode city coordinates using Open-Meteo's fully keyless, fast Geocoding API
            val geocodeUrl = "https://geocoding-api.open-meteo.com/v1/search?name=${Uri.encode(cityName)}&count=1&language=en"
            val geoRequest = Request.Builder().url(geocodeUrl).build()
            val geoResponse = client.newCall(geoRequest).execute()

            var lat = 51.5074
            var lon = -0.1278
            var resolvedName = cityName

            if (geoResponse.isSuccessful) {
                val body = geoResponse.body?.string()
                if (!body.isNullOrEmpty()) {
                    val json = JSONObject(body)
                    val results = json.optJSONArray("results")
                    if (results != null && results.length() > 0) {
                        val first = results.getJSONObject(0)
                        lat = first.optDouble("latitude", lat)
                        lon = first.optDouble("longitude", lon)
                        val country = first.optString("country")
                        resolvedName = first.optString("name") + if (country.isNotEmpty()) ", $country" else ""
                    }
                }
            }

            // 2. Fetch current and hourly conditions
            val forecastUrl = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,relative_humidity_2m,weather_code,is_day,wind_speed_10m&hourly=temperature_2m,weather_code&forecast_days=1"
            val forecastRequest = Request.Builder().url(forecastUrl).build()
            val forecastResponse = client.newCall(forecastRequest).execute()
            if (!forecastResponse.isSuccessful) return null

            val forecastBody = forecastResponse.body?.string() ?: return null
            val fJson = JSONObject(forecastBody)

            val currentObj = fJson.getJSONObject("current")
            val rawTemp = currentObj.getDouble("temperature_2m")
            val humidity = currentObj.optInt("relative_humidity_2m", 50).toString() + "%"
            val wind = currentObj.optDouble("wind_speed_10m", 10.0).toString() + " km/h"
            val weatherCode = currentObj.optInt("weather_code", 0)
            val isDay = currentObj.optInt("is_day", 1) == 1

            // Parse Hourly Forecast Data for nice weather visual cards
            val hourlyObj = fJson.getJSONObject("hourly")
            val timesArray = hourlyObj.getJSONArray("time")
            val tempsArray = hourlyObj.getJSONArray("temperature_2m")
            val codesArray = hourlyObj.getJSONArray("weather_code")

            val hourlyItems = mutableListOf<HourlyForecastItem>()
            val maxLen = minOf(timesArray.length(), 6) // Map first 6 hours
            for (i in 0 until maxLen) {
                val fullTime = timesArray.getString(i) // format: e.g. "2024-06-02T13:00"
                val hourStr = try {
                    fullTime.split("T")[1] // extract e.g. "13:00"
                } catch (e: Exception) {
                    "00:00"
                }
                val hTemp = tempsArray.getDouble(i).toString() + "°"
                val hCode = codesArray.getInt(i)

                hourlyItems.add(
                    HourlyForecastItem(
                        time = hourStr,
                        temp = hTemp,
                        iconType = getWeatherIconType(hCode)
                    )
                )
            }

            val (condition, iconType) = mapWmoCode(weatherCode)

            var tMax = "${rawTemp.toInt() + 3}°C"
            var tMin = "${rawTemp.toInt() - 4}°C"

            val weatherObj = RichPreviewData.Weather(
                location = resolvedName,
                temp = "${rawTemp.toInt()}°C",
                condition = condition,
                humidity = humidity,
                windSpeed = wind,
                iconType = iconType,
                isDay = isDay,
                tempMax = tMax,
                tempMin = tMin,
                hourlyForecast = hourlyItems
            )

            synchronized(weatherCache) {
                if (weatherCache.size >= 50) {
                    val oldestKey = weatherCache.keys.firstOrNull()
                    if (oldestKey != null) {
                        weatherCache.remove(oldestKey)
                    }
                }
                weatherCache[cacheKey] = weatherObj
            }
            return weatherObj
        } catch (e: Exception) {
            Log.e(TAG, "Failed resolving location or weather stats", e)
        }
        return null
    }

    private fun getWeatherIconType(wmoCode: Int): String {
        return mapWmoCode(wmoCode).second
    }

    private fun mapWmoCode(code: Int): Pair<String, String> {
        return when (code) {
            0 -> "Clear Sky / Ясно" to "sun"
            1, 2, 3 -> "Partly Cloudy / Переменная облачность" to "cloud"
            45, 48 -> "Foggy / Туман" to "cloud"
            51, 53, 55 -> "Light Drizzle / Морось" to "rain"
            61, 63, 65 -> "Heavy Rain / Сильный дождь" to "rain"
            71, 73, 75 -> "Snowy / Снегопад" to "snow"
            77 -> "Snow Grains / Снежная крупа" to "snow"
            80, 81, 82 -> "Rain Showers / Кратковременные осадки" to "rain"
            85, 86 -> "Snow Showers / Снежные ливни" to "snow"
            95, 96, 99 -> "Thunderstorm / Гроза" to "thunder"
            else -> "Cloudy / Облачно" to "cloud"
        }
    }
}
