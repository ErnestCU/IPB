package com.example.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "products")
data class Product(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val price: Double,
    val stock: Int = 0,
    val lastModified: Long = System.currentTimeMillis(),
    val myProfit: Double = 0.0
) {
    // Calculated profit margin per item is now defined manually by the user
    val profitMargin: Double
        get() = myProfit
}
