package com.example.data.local

import androidx.room.Entity

@Entity(
    tableName = "historical_rates",
    primaryKeys = ["code", "date"]
)
data class HistoricalRateEntity(
    val code: String,
    val date: String, // YYYY-MM-DD
    val rate: Double, // Rate relative to USD (USD = 1.0)
    val timestamp: Long
)
