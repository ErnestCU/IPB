package com.example.data.dao

import androidx.room.*
import com.example.data.entity.InventoryLog
import kotlinx.coroutines.flow.Flow

@Dao
interface InventoryLogDao {
    @Query("SELECT * FROM inventory_logs ORDER BY timestamp DESC")
    fun getAllLogs(): Flow<List<InventoryLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: InventoryLog): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllLogs(logs: List<InventoryLog>)

    @Query("DELETE FROM inventory_logs")
    suspend fun clearLogs()

    @Query("DELETE FROM inventory_logs WHERE id = :id")
    suspend fun deleteLogById(id: Int)

    @Query("DELETE FROM inventory_logs WHERE productId = :productId")
    suspend fun deleteLogsByProductId(productId: Int)
}
