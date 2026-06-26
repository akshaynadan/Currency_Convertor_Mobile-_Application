package com.example.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface CurrencyDao {
    @Query("SELECT * FROM currency_rates ORDER BY code ASC")
    fun getAllRates(): Flow<List<CurrencyEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRates(rates: List<CurrencyEntity>)

    @Query("SELECT * FROM currency_rates WHERE code = :code")
    suspend fun getRateByCode(code: String): CurrencyEntity?

    @Query("SELECT * FROM historical_rates WHERE code = :code ORDER BY date ASC")
    fun getHistoricalRates(code: String): Flow<List<HistoricalRateEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistoricalRates(rates: List<HistoricalRateEntity>)

    @Query("SELECT COUNT(*) FROM historical_rates WHERE code = :code")
    suspend fun getHistoricalCount(code: String): Int

    // Favorite/Watchlist Currencies
    @Query("SELECT * FROM favorite_currencies ORDER BY addedAt DESC")
    fun getFavoriteCurrencies(): Flow<List<FavoriteCurrencyEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(favorite: FavoriteCurrencyEntity)

    @Query("DELETE FROM favorite_currencies WHERE code = :code")
    suspend fun removeFavorite(code: String)

    @Query("SELECT EXISTS(SELECT 1 FROM favorite_currencies WHERE code = :code)")
    suspend fun isFavorite(code: String): Boolean

    // Favorite Exchanges
    @Query("SELECT * FROM favorite_exchanges ORDER BY addedAt DESC")
    fun getFavoriteExchanges(): Flow<List<FavoriteExchangeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavoriteExchange(exchange: FavoriteExchangeEntity)

    @Query("DELETE FROM favorite_exchanges WHERE fromCode = :fromCode AND toCode = :toCode")
    suspend fun removeFavoriteExchange(fromCode: String, toCode: String)

    @Query("SELECT EXISTS(SELECT 1 FROM favorite_exchanges WHERE fromCode = :fromCode AND toCode = :toCode)")
    suspend fun isFavoriteExchange(fromCode: String, toCode: String): Boolean

    // Transaction History
    @Query("SELECT * FROM transaction_history ORDER BY timestamp DESC LIMIT 50")
    fun getTransactionHistory(): Flow<List<TransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionEntity)

    @Query("DELETE FROM transaction_history")
    suspend fun clearTransactionHistory()

    // User Profile
    @Query("SELECT * FROM user_profile WHERE id = 1 LIMIT 1")
    fun getUserProfile(): Flow<UserProfileEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUserProfile(profile: UserProfileEntity)
}
