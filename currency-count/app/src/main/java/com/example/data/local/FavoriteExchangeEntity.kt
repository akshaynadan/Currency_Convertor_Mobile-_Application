package com.example.data.local

import androidx.room.Entity

@Entity(tableName = "favorite_exchanges", primaryKeys = ["fromCode", "toCode"])
data class FavoriteExchangeEntity(
    val fromCode: String,
    val toCode: String,
    val addedAt: Long = System.currentTimeMillis()
)
