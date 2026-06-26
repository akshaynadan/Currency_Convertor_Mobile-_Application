package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val name: String = "Admin",
    val email: String = "admin@currencycount.com",
    val homeCurrency: String = "USD",
    val travelGoal: String = "Exploring the wonders of the world!",
    val isLoggedIn: Boolean = false
)
