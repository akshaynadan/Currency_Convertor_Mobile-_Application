package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "currency_rates")
data class CurrencyEntity(
    @PrimaryKey val code: String,
    val rate: Double, // Rate relative to USD (USD = 1.0)
    val name: String,
    val symbol: String,
    val flag: String,
    val lastUpdated: Long
)
