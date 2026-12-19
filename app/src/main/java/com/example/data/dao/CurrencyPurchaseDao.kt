package com.example.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.entity.CurrencyPurchase
import kotlinx.coroutines.flow.Flow

@Dao
interface CurrencyPurchaseDao {
    @Query("SELECT * FROM currency_purchases ORDER BY timestamp DESC")
    fun getAllPurchases(): Flow<List<CurrencyPurchase>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchase(purchase: CurrencyPurchase): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllPurchases(purchases: List<CurrencyPurchase>)

    @Query("DELETE FROM currency_purchases")
    suspend fun clearPurchases()

    @Query("DELETE FROM currency_purchases WHERE id = :id")
    suspend fun deletePurchaseById(id: Int)
}
