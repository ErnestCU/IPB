package com.example.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "inventory_logs")
data class InventoryLog(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val productId: Int,
    val productName: String,
    val changeAmount: Int,
    val type: String, // "ENTRADA" or "SALIDA"
    val timestamp: Long = System.currentTimeMillis(),
    val monthYear: String, // format: "MM-yyyy" (e.g. "06-2026")
    val isManual: Boolean = false
)
