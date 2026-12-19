package com.example.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.dao.ProductDao
import com.example.data.dao.SaleDao
import com.example.data.dao.CurrencyPurchaseDao
import com.example.data.dao.InventoryLogDao
import com.example.data.entity.Product
import com.example.data.entity.Sale
import com.example.data.entity.CurrencyPurchase
import com.example.data.entity.InventoryLog

@Database(entities = [Product::class, Sale::class, CurrencyPurchase::class, InventoryLog::class], version = 8, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun saleDao(): SaleDao
    abstract fun currencyPurchaseDao(): CurrencyPurchaseDao
    abstract fun inventoryLogDao(): InventoryLogDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "control_ventas_ipb_db"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
