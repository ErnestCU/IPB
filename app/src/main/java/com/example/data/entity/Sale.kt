package com.example.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sales")
data class Sale(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val productId: Int,
    val productName: String,
    val priceAtSale: Double,
    val quantity: Int,
    val paymentMethod: String, // "Efectivo", "Transferencia", or "Fiado"
    val timestamp: Long = System.currentTimeMillis(),
    val isPaid: Boolean = true,
    val debtorName: String? = null,
    val profitAtSale: Double = 0.0 // Unit profit at the time of sale
) {
    // Total revenue from this sale
    val totalRevenue: Double
        get() = priceAtSale * quantity

    // Total business profit from this sale based on stored unit profit
    val totalProfit: Double
        get() = profitAtSale * quantity
}
