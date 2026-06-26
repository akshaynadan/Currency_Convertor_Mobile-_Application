package com.example.data.repository

import com.example.data.api.CurrencyApiService
import com.example.data.local.CurrencyDao
import com.example.data.local.CurrencyEntity
import com.example.data.local.HistoricalRateEntity
import com.example.data.local.FavoriteCurrencyEntity
import com.example.data.local.FavoriteExchangeEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserProfileEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.text.SimpleDateFormat
import java.util.*
import kotlin.random.Random

class CurrencyRepository(private val currencyDao: CurrencyDao) {

    private val apiService: CurrencyApiService by lazy {
        val okHttpClient = OkHttpClient.Builder().build()
        Retrofit.Builder()
            .baseUrl("https://open.er-api.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()
            .create(CurrencyApiService::class.java)
    }

    val allRates: Flow<List<CurrencyEntity>> = currencyDao.getAllRates()

    fun getHistoricalRates(code: String): Flow<List<HistoricalRateEntity>> {
        // Trigger offline on-demand check and seed in a background job
        @OptIn(kotlinx.coroutines.DelicateCoroutinesApi::class)
        GlobalScope.launch(Dispatchers.IO) {
            ensureHistoricalRatesExist(code)
        }
        return currencyDao.getHistoricalRates(code)
    }

    suspend fun ensureHistoricalRatesExist(code: String) {
        val count = currencyDao.getHistoricalCount(code)
        if (count == 0) {
            val currentRateEntity = currencyDao.getRateByCode(code)
            val rate = currentRateEntity?.rate ?: 1.0
            
            val historicalList = mutableListOf<HistoricalRateEntity>()
            val calendar = Calendar.getInstance()
            val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            
            val random = Random(code.hashCode())
            var historicalRate = rate
            
            for (i in 29 downTo 0) {
                calendar.time = Date()
                calendar.add(Calendar.DAY_OF_YEAR, -i)
                val dateStr = dateFormat.format(calendar.time)
                
                val pctChange = (random.nextDouble() - 0.5) * 0.02
                historicalRate *= (1.0 + pctChange)
                historicalRate = historicalRate * 0.95 + rate * 0.05

                historicalList.add(
                    HistoricalRateEntity(
                        code = code,
                        date = dateStr,
                        rate = historicalRate,
                        timestamp = calendar.timeInMillis
                    )
                )
            }
            currencyDao.insertHistoricalRates(historicalList)
        }
    }

    // Favorites / Watchlist
    val favorites: Flow<List<FavoriteCurrencyEntity>> = currencyDao.getFavoriteCurrencies()

    suspend fun addFavorite(code: String) {
        currencyDao.addFavorite(FavoriteCurrencyEntity(code))
    }

    suspend fun removeFavorite(code: String) {
        currencyDao.removeFavorite(code)
    }

    suspend fun isFavorite(code: String): Boolean {
        return currencyDao.isFavorite(code)
    }

    // Favorite Exchanges
    val favoriteExchanges: Flow<List<FavoriteExchangeEntity>> = currencyDao.getFavoriteExchanges()

    suspend fun addFavoriteExchange(fromCode: String, toCode: String) {
        currencyDao.addFavoriteExchange(FavoriteExchangeEntity(fromCode, toCode))
    }

    suspend fun removeFavoriteExchange(fromCode: String, toCode: String) {
        currencyDao.removeFavoriteExchange(fromCode, toCode)
    }

    suspend fun isFavoriteExchange(fromCode: String, toCode: String): Boolean {
        return currencyDao.isFavoriteExchange(fromCode, toCode)
    }

    // Transactions History
    val transactionHistory: Flow<List<TransactionEntity>> = currencyDao.getTransactionHistory()

    suspend fun insertTransaction(fromCode: String, toCode: String, fromAmount: Double, toAmount: Double, rate: Double) {
        currencyDao.insertTransaction(
            TransactionEntity(
                fromCode = fromCode,
                toCode = toCode,
                fromAmount = fromAmount,
                toAmount = toAmount,
                rate = rate
            )
        )
    }

    suspend fun clearTransactionHistory() {
        currencyDao.clearTransactionHistory()
    }

    // User Profile
    val userProfile: Flow<UserProfileEntity?> = currencyDao.getUserProfile()

    suspend fun saveUserProfile(profile: UserProfileEntity) {
        currencyDao.insertUserProfile(profile)
    }

    suspend fun refreshRates(baseCode: String = "USD"): Result<Unit> {
        return try {
            val response = apiService.getLatestRates(baseCode)
            if (response.result == "success") {
                val now = System.currentTimeMillis()
                val entities = response.rates.map { (code, rate) ->
                    val (name, symbol, flag) = getCurrencyMetadata(code)
                    CurrencyEntity(
                        code = code,
                        rate = rate,
                        name = name,
                        symbol = symbol,
                        flag = flag,
                        lastUpdated = now
                    )
                }
                currencyDao.insertRates(entities)

                // Initialize historical rates for major currencies if database is empty
                initializeHistoricalRatesIfNeeded(response.rates)
                Result.success(Unit)
            } else {
                Result.failure(Exception("API returned failure status"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun initializeHistoricalRatesIfNeeded(currentRates: Map<String, Double>) {
        val majorCurrencies = listOf("USD", "EUR", "GBP", "JPY", "AUD", "CAD", "CHF", "CNY", "INR", "SGD")
        
        for (code in majorCurrencies) {
            val rate = currentRates[code] ?: continue
            val count = currencyDao.getHistoricalCount(code)
            if (count == 0) {
                // Generate 30 days of realistic historical rates
                val historicalList = mutableListOf<HistoricalRateEntity>()
                val calendar = Calendar.getInstance()
                val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                
                val random = Random(code.hashCode())
                var historicalRate = rate
                
                for (i in 29 downTo 0) {
                    calendar.time = Date()
                    calendar.add(Calendar.DAY_OF_YEAR, -i)
                    val dateStr = dateFormat.format(calendar.time)
                    
                    val pctChange = (random.nextDouble() - 0.5) * 0.02
                    historicalRate *= (1.0 + pctChange)
                    
                    historicalRate = historicalRate * 0.95 + rate * 0.05

                    historicalList.add(
                        HistoricalRateEntity(
                            code = code,
                            date = dateStr,
                            rate = historicalRate,
                            timestamp = calendar.timeInMillis
                        )
                    )
                }
                currencyDao.insertHistoricalRates(historicalList)
            }
        }
    }

    companion object {
        fun getCurrencyMetadata(code: String): Triple<String, String, String> {
            return when (code) {
                "USD" -> Triple("US Dollar", "$", "🇺🇸")
                "EUR" -> Triple("Euro", "€", "🇪🇺")
                "GBP" -> Triple("British Pound", "£", "🇬🇧")
                "JPY" -> Triple("Japanese Yen", "¥", "🇯🇵")
                "AUD" -> Triple("Australian Dollar", "$", "🇦🇺")
                "CAD" -> Triple("Canadian Dollar", "$", "🇨🇦")
                "CHF" -> Triple("Swiss Franc", "Fr", "🇨🇭")
                "CNY" -> Triple("Chinese Yuan", "¥", "🇨🇳")
                "INR" -> Triple("Indian Rupee", "₹", "🇮🇳")
                "NZD" -> Triple("New Zealand Dollar", "$", "🇳🇿")
                "BRL" -> Triple("Brazilian Real", "R$", "🇧🇷")
                "RUB" -> Triple("Russian Ruble", "₽", "🇷🇺")
                "ZAR" -> Triple("South African Rand", "R", "🇿🇦")
                "MXN" -> Triple("Mexican Peso", "$", "🇲🇽")
                "SGD" -> Triple("Singapore Dollar", "$", "🇸🇬")
                "HKD" -> Triple("Hong Kong Dollar", "$", "🇭🇰")
                "SEK" -> Triple("Swedish Krona", "kr", "🇸🇪")
                "KRW" -> Triple("South Korean Won", "₩", "🇰🇷")
                "TRY" -> Triple("Turkish Lira", "₺", "🇹🇷")
                "NOK" -> Triple("Norwegian Krone", "kr", "🇳🇴")
                "DKK" -> Triple("Danish Krone", "kr", "🇩🇰")
                "PLN" -> Triple("Polish Zloty", "zł", "🇵🇱")
                "THB" -> Triple("Thai Baht", "฿", "🇹🇭")
                "IDR" -> Triple("Indonesian Rupiah", "Rp", "🇮🇩")
                "HUF" -> Triple("Hungarian Forint", "Ft", "🇭🇺")
                "ILS" -> Triple("Israeli Shekel", "₪", "🇮🇱")
                "MYR" -> Triple("Malaysian Ringgit", "RM", "🇲🇾")
                "PHP" -> Triple("Philippine Peso", "₱", "🇵🇭")
                "AED" -> Triple("UAE Dirham", "د.إ", "🇦🇪")
                "SAR" -> Triple("Saudi Riyal", "ر.س", "🇸🇦")
                "CLP" -> Triple("Chilean Peso", "$", "🇨🇱")
                "COP" -> Triple("Colombian Peso", "$", "🇨🇴")
                "EGP" -> Triple("Egyptian Pound", "E£", "🇪🇬")
                "PKR" -> Triple("Pakistani Rupee", "₨", "🇵🇰")
                "KWD" -> Triple("Kuwaiti Dinar", "د.ك", "🇰🇼")
                "QAR" -> Triple("Qatari Riyal", "ر.ق", "🇶🇦")
                "ARS" -> Triple("Argentine Peso", "$", "🇦🇷")
                "PEN" -> Triple("Peruvian Sol", "S/.", "🇵🇪")
                "VND" -> Triple("Vietnamese Dong", "₫", "🇻🇳")
                else -> {
                    val flagEmoji = if (code.length >= 2) {
                        try {
                            val firstChar = Character.codePointAt(code, 0) - 0x41 + 0x1F1E6
                            val secondChar = Character.codePointAt(code, 1) - 0x41 + 0x1F1E6
                            String(Character.toChars(firstChar)) + String(Character.toChars(secondChar))
                        } catch (e: Exception) {
                            "🌐"
                        }
                    } else {
                        "🌐"
                    }
                    Triple("$code Currency", code, flagEmoji)
                }
            }
        }
    }
}
