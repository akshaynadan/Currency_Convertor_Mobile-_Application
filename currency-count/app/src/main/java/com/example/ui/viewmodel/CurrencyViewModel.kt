package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.CurrencyEntity
import com.example.data.local.HistoricalRateEntity
import com.example.data.local.FavoriteCurrencyEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserProfileEntity
import com.example.data.repository.CurrencyRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class CurrencyViewModel(private val repository: CurrencyRepository) : ViewModel() {

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    // Base inputs for Currency Converter
    private val _fromCurrency = MutableStateFlow("USD")
    val fromCurrency: StateFlow<String> = _fromCurrency.asStateFlow()

    private val _toCurrency = MutableStateFlow("EUR")
    val toCurrency: StateFlow<String> = _toCurrency.asStateFlow()

    private val _fromAmount = MutableStateFlow("1.00")
    val fromAmount: StateFlow<String> = _fromAmount.asStateFlow()

    // Selected currency for the historic chart on the home page
    val selectedChartCurrency: StateFlow<String> = _toCurrency

    // Fetch rates from Room database
    val allRates: StateFlow<List<CurrencyEntity>> = repository.allRates
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Filter rates based on search query
    val filteredRates: StateFlow<List<CurrencyEntity>> = combine(allRates, _searchQuery) { rates, query ->
        if (query.isBlank()) {
            rates
        } else {
            rates.filter {
                it.code.contains(query, ignoreCase = true) || 
                it.name.contains(query, ignoreCase = true)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Top most exchanged currencies to highlight on home page
    val topExchangedRates: StateFlow<List<CurrencyEntity>> = allRates.map { rates ->
        val majorCodes = listOf("USD", "EUR", "GBP", "JPY", "AUD", "CAD", "CHF", "CNY", "INR", "SGD")
        rates.filter { it.code in majorCodes }
            .sortedBy { majorCodes.indexOf(it.code) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Historical rates flow for the selected currency pair (from -> to) dynamically computed
    val historicalRates: StateFlow<List<HistoricalRateEntity>> = combine(
        _fromCurrency.flatMapLatest { repository.getHistoricalRates(it) },
        _toCurrency.flatMapLatest { repository.getHistoricalRates(it) },
        _fromCurrency,
        _toCurrency
    ) { fromHistory, toHistory, fromCode, toCode ->
        if (fromCode == "USD") {
            toHistory
        } else if (toCode == "USD") {
            fromHistory.map {
                it.copy(rate = if (it.rate != 0.0) 1.0 / it.rate else 1.0)
            }
        } else {
            val toMap = toHistory.associateBy { it.date }
            fromHistory.mapNotNull { fromEntity ->
                val toEntity = toMap[fromEntity.date] ?: return@mapNotNull null
                val crossRate = if (fromEntity.rate != 0.0) toEntity.rate / fromEntity.rate else 0.0
                HistoricalRateEntity(
                    code = toCode,
                    date = fromEntity.date,
                    rate = crossRate,
                    timestamp = fromEntity.timestamp
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Calculated conversion result
    val convertedAmount: StateFlow<String> = combine(
        allRates, _fromCurrency, _toCurrency, _fromAmount
    ) { rates, from, to, amountStr ->
        val amount = amountStr.toDoubleOrNull() ?: 0.0
        if (amount <= 0.0 || rates.isEmpty()) return@combine "0.00"

        val fromRate = rates.find { it.code == from }?.rate ?: 1.0
        val toRate = rates.find { it.code == to }?.rate ?: 1.0

        // Conversion math: Convert fromAmount -> USD, then USD -> toCurrency
        // Since rates are cached relative to USD (USD rate is 1.0, EUR is ~0.92, etc.)
        val amountInUsd = amount / fromRate
        val converted = amountInUsd * toRate

        String.format(Locale.US, "%.2f", converted)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "0.00")

    // Favorites / Watchlist codes
    val favorites: StateFlow<List<String>> = repository.favorites
        .map { list -> list.map { it.code } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Favorite Exchanges
    val favoriteExchanges: StateFlow<List<com.example.data.local.FavoriteExchangeEntity>> = repository.favoriteExchanges
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // User Profile
    val userProfile: StateFlow<UserProfileEntity?> = repository.userProfile
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Filter rates that are in the user's Watchlist
    val watchlistRates: StateFlow<List<CurrencyEntity>> = combine(allRates, favorites) { rates, favs ->
        rates.filter { it.code in favs }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Dark Mode Toggle state
    private val _isDarkMode = MutableStateFlow(false)
    val isDarkMode: StateFlow<Boolean> = _isDarkMode.asStateFlow()

    // Transaction History flow
    val transactionHistory: StateFlow<List<TransactionEntity>> = repository.transactionHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Recent currencies used in transactions
    val recentExchanges: StateFlow<List<String>> = transactionHistory.map { history ->
        history.flatMap { listOf(it.fromCode, it.toCode) }
            .distinct()
            .take(6)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Favorite/Watchlist Toggle
    fun toggleFavorite(code: String) {
        viewModelScope.launch {
            if (favorites.value.contains(code)) {
                repository.removeFavorite(code)
            } else {
                repository.addFavorite(code)
            }
        }
    }

    // Toggle Favorite Exchange Pair
    fun toggleFavoriteExchange(fromCode: String, toCode: String) {
        viewModelScope.launch {
            val isFav = favoriteExchanges.value.any { it.fromCode == fromCode && it.toCode == toCode }
            if (isFav) {
                repository.removeFavoriteExchange(fromCode, toCode)
            } else {
                repository.addFavoriteExchange(fromCode, toCode)
            }
        }
    }

    // Dark Mode Toggle
    fun toggleDarkMode() {
        _isDarkMode.value = !_isDarkMode.value
    }

    // Record exchange to history
    fun recordConversion() {
        val amountStr = _fromAmount.value
        val amount = amountStr.toDoubleOrNull() ?: 0.0
        if (amount <= 0.0) return

        viewModelScope.launch {
            val from = _fromCurrency.value
            val to = _toCurrency.value
            val rates = allRates.value
            if (rates.isEmpty()) return@launch

            val fromRate = rates.find { it.code == from }?.rate ?: 1.0
            val toRate = rates.find { it.code == to }?.rate ?: 1.0
            val amountInUsd = amount / fromRate
            val converted = amountInUsd * toRate
            val rate = toRate / fromRate

            repository.insertTransaction(
                fromCode = from,
                toCode = to,
                fromAmount = amount,
                toAmount = converted,
                rate = rate
            )
        }
    }

    // Clear history
    fun clearTransactionHistory() {
        viewModelScope.launch {
            repository.clearTransactionHistory()
        }
    }

    // Readable last updated timestamp
    val lastUpdatedTime: StateFlow<String?> = allRates.map { rates ->
        val timestamp = rates.firstOrNull()?.lastUpdated ?: return@map null
        val formatter = SimpleDateFormat("MMM d, yyyy h:mm a", Locale.getDefault())
        formatter.format(Date(timestamp))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        // Initial fetch of live rates
        refreshRates()
        startAutoRefresh()

        // Seed default profile if not exists
        viewModelScope.launch {
            val exists = repository.userProfile.first()
            if (exists == null) {
                repository.saveUserProfile(UserProfileEntity(isLoggedIn = false))
            }
        }
    }

    fun login(username: String, password: String): Boolean {
        if (username.trim().equals("Admin", ignoreCase = true) && password == "Admin") {
            viewModelScope.launch {
                val current = repository.userProfile.first() ?: UserProfileEntity()
                repository.saveUserProfile(current.copy(isLoggedIn = true, name = username.trim()))
            }
            return true
        }
        return false
    }

    fun logout() {
        viewModelScope.launch {
            val current = repository.userProfile.first() ?: UserProfileEntity()
            repository.saveUserProfile(current.copy(isLoggedIn = false))
        }
    }

    fun updateProfile(name: String, email: String, homeCurrency: String, travelGoal: String) {
        viewModelScope.launch {
            val current = repository.userProfile.first() ?: UserProfileEntity()
            repository.saveUserProfile(
                current.copy(
                    name = name,
                    email = email,
                    homeCurrency = homeCurrency,
                    travelGoal = travelGoal
                )
            )
            _fromCurrency.value = homeCurrency
        }
    }

    private fun startAutoRefresh() {
        viewModelScope.launch {
            while (true) {
                kotlinx.coroutines.delay(30000)
                refreshRates()
            }
        }
    }

    fun refreshRates() {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            repository.refreshRates().fold(
                onSuccess = {
                    _isLoading.value = false
                },
                onFailure = { error ->
                    _isLoading.value = false
                    _errorMessage.value = error.localizedMessage ?: "Failed to update rates. Using cached rates instead."
                }
            )
        }
    }

    fun setFromCurrency(code: String) {
        _fromCurrency.value = code
    }

    fun setToCurrency(code: String) {
        _toCurrency.value = code
    }

    fun setFromAmount(amount: String) {
        // Allow only valid decimal numbers or empty string
        if (amount.isEmpty() || amount.matches(Regex("^\\d*\\.?\\d*$"))) {
            _fromAmount.value = amount
        }
    }

    fun setSelectedChartCurrency(code: String) {
        _toCurrency.value = code
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun swapCurrencies() {
        val temp = _fromCurrency.value
        _fromCurrency.value = _toCurrency.value
        _toCurrency.value = temp
    }
}

class CurrencyViewModelFactory(private val repository: CurrencyRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(CurrencyViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return CurrencyViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
