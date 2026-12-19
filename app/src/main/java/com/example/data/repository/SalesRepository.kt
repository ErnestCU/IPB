package com.example.data.repository

import com.example.data.dao.ProductDao
import com.example.data.dao.SaleDao
import com.example.data.dao.CurrencyPurchaseDao
import com.example.data.dao.InventoryLogDao
import com.example.data.entity.Product
import com.example.data.entity.Sale
import com.example.data.entity.CurrencyPurchase
import com.example.data.entity.InventoryLog
import kotlinx.coroutines.flow.Flow

class SalesRepository(
    private val productDao: ProductDao,
    private val saleDao: SaleDao,
    private val currencyPurchaseDao: CurrencyPurchaseDao,
    private val inventoryLogDao: InventoryLogDao
) {
    val allProducts: Flow<List<Product>> = productDao.getAllProducts()
    val allSales: Flow<List<Sale>> = saleDao.getAllSales()
    val allPurchases: Flow<List<CurrencyPurchase>> = currencyPurchaseDao.getAllPurchases()
    val allLogs: Flow<List<InventoryLog>> = inventoryLogDao.getAllLogs()

    suspend fun getProductByName(name: String): Product? {
        return productDao.getProductByName(name)
    }

    suspend fun insertInventoryLog(log: InventoryLog): Long {
        return inventoryLogDao.insertLog(log)
    }

    suspend fun deleteLogsByProductId(productId: Int) {
        inventoryLogDao.deleteLogsByProductId(productId)
    }

    fun searchProducts(query: String): Flow<List<Product>> {
        val formattedQuery = "%$query%"
        return productDao.searchProducts(formattedQuery)
    }

    suspend fun insertProduct(product: Product): Long {
        return productDao.insertProduct(product)
    }

    suspend fun updateProduct(product: Product) {
        productDao.updateProduct(product)
    }

    suspend fun deleteProduct(product: Product) {
        productDao.deleteProduct(product)
    }

    suspend fun getProductById(id: Int): Product? {
        return productDao.getProductById(id)
    }

    fun getSalesBetween(startTime: Long, endTime: Long): Flow<List<Sale>> {
        return saleDao.getSalesBetween(startTime, endTime)
    }

    suspend fun insertSale(sale: Sale): Long {
        return saleDao.insertSale(sale)
    }

    suspend fun deleteSale(sale: Sale) {
        saleDao.deleteSale(sale)
    }

    suspend fun deleteSaleById(saleId: Int) {
        saleDao.deleteSaleById(saleId)
    }

    suspend fun getSaleById(saleId: Int): Sale? {
        return saleDao.getSaleById(saleId)
    }

    suspend fun updateSale(sale: Sale) {
        saleDao.updateSale(sale)
    }

    suspend fun insertPurchase(purchase: CurrencyPurchase): Long {
        return currencyPurchaseDao.insertPurchase(purchase)
    }

    suspend fun deletePurchaseById(id: Int) {
        currencyPurchaseDao.deletePurchaseById(id)
    }

    suspend fun insertAllProducts(products: List<Product>) {
        productDao.insertAllProducts(products)
    }

    suspend fun clearProducts() {
        productDao.clearProducts()
    }

    suspend fun insertAllSales(sales: List<Sale>) {
        saleDao.insertAllSales(sales)
    }

    suspend fun clearSales() {
        saleDao.clearSales()
    }

    suspend fun insertAllPurchases(purchases: List<CurrencyPurchase>) {
        currencyPurchaseDao.insertAllPurchases(purchases)
    }

    suspend fun clearPurchases() {
        currencyPurchaseDao.clearPurchases()
    }

    suspend fun insertAllLogs(logs: List<InventoryLog>) {
        inventoryLogDao.insertAllLogs(logs)
    }

    suspend fun clearLogs() {
        inventoryLogDao.clearLogs()
    }
}
