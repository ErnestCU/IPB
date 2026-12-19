package com.example.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "currency_purchases")
data class CurrencyPurchase(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val usdAmount: Double,
    val rate: Double,
    val timestamp: Long = System.currentTimeMillis()
) {
    val totalCost: Double
        get() = usdAmount * rate
}
