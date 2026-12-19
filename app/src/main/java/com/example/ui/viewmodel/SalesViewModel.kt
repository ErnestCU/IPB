package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.AppDatabase
import com.example.data.entity.Product
import com.example.data.entity.Sale
import com.example.data.entity.CurrencyPurchase
import com.example.data.entity.InventoryLog
import com.example.data.repository.SalesRepository
import com.example.data.network.BackupApiManager
import com.example.data.network.SyncRequest
import com.example.data.network.SyncResponse
import com.example.utils.GoogleDriveBackupHelper
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class ProductSortOption {
    ALPHABETICAL,
    LATEST_ENTRY
}

class SalesViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: SalesRepository

    val allProducts: StateFlow<List<Product>>
    val allSales: StateFlow<List<Sale>>
    val allPurchases: StateFlow<List<CurrencyPurchase>>
    val allLogs: StateFlow<List<InventoryLog>>

    // Sorting Option for catalog
    private val _productSortOption = MutableStateFlow(ProductSortOption.ALPHABETICAL)
    val productSortOption: StateFlow<ProductSortOption> = _productSortOption.asStateFlow()

    fun setProductSortOption(option: ProductSortOption) {
        _productSortOption.value = option
    }

    // Search and Autocomplete Query
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    // Filtered list of products based on query
    val productSearchResults: StateFlow<List<Product>>

    init {
        val database = AppDatabase.getDatabase(application)
        repository = SalesRepository(
            database.productDao(),
            database.saleDao(),
            database.currencyPurchaseDao(),
            database.inventoryLogDao()
        )

        allProducts = repository.allProducts.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        allSales = repository.allSales.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        allPurchases = repository.allPurchases.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        allLogs = repository.allLogs.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        // Reactive search matching either name
        productSearchResults = _searchQuery
            .debounce(150)
            .flatMapLatest { query ->
                if (query.isBlank()) {
                    repository.allProducts
                } else {
                    repository.searchProducts(query)
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    private fun formatMonthYear(timestamp: Long): String {
        val sdf = SimpleDateFormat("MM-yyyy", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    // Product actions
    fun addProduct(name: String, price: Double, stock: Int = 0, myProfit: Double = 0.0, onComplete: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val trimmedName = name.trim()
            val existingProduct = repository.getProductByName(trimmedName)
            if (existingProduct != null) {
                // If product already exists with same name, merge/add the stock instead of creating a duplicate
                val updatedStock = existingProduct.stock + stock
                val updatedProduct = existingProduct.copy(
                    price = price,
                    stock = updatedStock,
                    myProfit = if (myProfit != 0.0) myProfit else existingProduct.myProfit,
                    lastModified = System.currentTimeMillis()
                )
                repository.updateProduct(updatedProduct)
                
                // Record stock entry (ENTRADA) if stock > 0
                if (stock > 0) {
                    val log = InventoryLog(
                        productId = existingProduct.id,
                        productName = existingProduct.name,
                        changeAmount = stock,
                        type = "ENTRADA",
                        timestamp = System.currentTimeMillis(),
                        monthYear = formatMonthYear(System.currentTimeMillis()),
                        isManual = true
                    )
                    repository.insertInventoryLog(log)
                }
                onComplete(existingProduct.id.toLong())
            } else {
                // Insert a new product
                val newProduct = Product(
                    name = trimmedName,
                    price = price,
                    stock = stock,
                    myProfit = myProfit,
                    lastModified = System.currentTimeMillis()
                )
                val newId = repository.insertProduct(newProduct)
                
                // Record initial stock entry (ENTRADA) if stock > 0
                if (stock > 0) {
                    val log = InventoryLog(
                        productId = newId.toInt(),
                        productName = trimmedName,
                        changeAmount = stock,
                        type = "ENTRADA",
                        timestamp = System.currentTimeMillis(),
                        monthYear = formatMonthYear(System.currentTimeMillis()),
                        isManual = true
                    )
                    repository.insertInventoryLog(log)
                }
                onComplete(newId)
            }
        }
    }

    fun updateProduct(product: Product) {
        viewModelScope.launch {
            val oldProduct = repository.getProductById(product.id)
            if (oldProduct != null) {
                val stockDiff = product.stock - oldProduct.stock
                if (stockDiff > 0) {
                    val log = InventoryLog(
                        productId = product.id,
                        productName = product.name,
                        changeAmount = stockDiff,
                        type = "ENTRADA",
                        timestamp = System.currentTimeMillis(),
                        monthYear = formatMonthYear(System.currentTimeMillis()),
                        isManual = true
                    )
                    repository.insertInventoryLog(log)
                } else if (stockDiff < 0) {
                    val log = InventoryLog(
                        productId = product.id,
                        productName = product.name,
                        changeAmount = -stockDiff,
                        type = "SALIDA",
                        timestamp = System.currentTimeMillis(),
                        monthYear = formatMonthYear(System.currentTimeMillis()),
                        isManual = true
                    )
                    repository.insertInventoryLog(log)
                }
            }
            val productToSave = product.copy(lastModified = System.currentTimeMillis())
            repository.updateProduct(productToSave)
        }
    }

    fun deleteProduct(product: Product) {
        viewModelScope.launch {
            repository.deleteProduct(product)
            repository.deleteLogsByProductId(product.id)
        }
    }

    // Sales actions
    fun recordSale(
        product: Product,
        quantity: Int,
        paymentMethod: String,
        timestamp: Long = System.currentTimeMillis(),
        debtorName: String? = null
    ) {
        viewModelScope.launch {
            val isPaid = paymentMethod.lowercase() != "fiado"
            val sale = Sale(
                productId = product.id,
                productName = product.name,
                priceAtSale = product.price,
                quantity = quantity,
                paymentMethod = paymentMethod,
                timestamp = timestamp,
                isPaid = isPaid,
                debtorName = debtorName?.trim(),
                profitAtSale = product.myProfit
            )
            repository.insertSale(sale)

            // Decrement stock from product inventory and update lastModified
            val updatedProduct = product.copy(
                stock = (product.stock - quantity).coerceAtLeast(0),
                lastModified = System.currentTimeMillis()
            )
            repository.updateProduct(updatedProduct)

            // Log sale outflow (SALIDA)
            val log = InventoryLog(
                productId = product.id,
                productName = product.name,
                changeAmount = quantity,
                type = "SALIDA",
                timestamp = timestamp,
                monthYear = formatMonthYear(timestamp)
            )
            repository.insertInventoryLog(log)
        }
    }

    fun deleteSaleById(saleId: Int) {
        viewModelScope.launch {
            val sale = repository.getSaleById(saleId)
            if (sale != null) {
                val product = repository.getProductById(sale.productId)
                if (product != null) {
                    val restoredProduct = product.copy(
                        stock = product.stock + sale.quantity,
                        lastModified = System.currentTimeMillis()
                    )
                    repository.updateProduct(restoredProduct)
                    
                    // Log the returned stock as entry (ENTRADA)
                    val log = InventoryLog(
                        productId = product.id,
                        productName = product.name,
                        changeAmount = sale.quantity,
                        type = "ENTRADA",
                        timestamp = System.currentTimeMillis(),
                        monthYear = formatMonthYear(System.currentTimeMillis())
                    )
                    repository.insertInventoryLog(log)
                }
                repository.deleteSaleById(saleId)
            }
        }
    }

    fun markSaleAsPaid(saleId: Int, paymentMethod: String) {
        viewModelScope.launch {
            val sale = repository.getSaleById(saleId)
            if (sale != null) {
                val updatedSale = sale.copy(
                    isPaid = true,
                    paymentMethod = paymentMethod // "Efectivo" or "Transferencia"
                )
                repository.updateSale(updatedSale)
            }
        }
    }

    // Time-based filtered sales
    val todaySales: StateFlow<List<Sale>> = allSales.map { salesList ->
        val startOfToday = getStartOfToday()
        salesList.filter { it.timestamp >= startOfToday }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val weeklySales: StateFlow<List<Sale>> = allSales.map { salesList ->
        val startOfWeek = getStartOfDaysAgo(7)
        salesList.filter { it.timestamp >= startOfWeek }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val monthlySales: StateFlow<List<Sale>> = allSales.map { salesList ->
        val startOfMonth = getStartOfDaysAgo(30)
        salesList.filter { it.timestamp >= startOfMonth }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Time-based filtered purchases
    val todayPurchases: StateFlow<List<CurrencyPurchase>> = allPurchases.map { list ->
        val startOfToday = getStartOfToday()
        list.filter { it.timestamp >= startOfToday }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun recordPurchase(usdAmount: Double, rate: Double, timestamp: Long = System.currentTimeMillis()) {
        viewModelScope.launch {
            val purchase = CurrencyPurchase(
                usdAmount = usdAmount,
                rate = rate,
                timestamp = timestamp
            )
            repository.insertPurchase(purchase)
        }
    }

    fun deletePurchaseById(purchaseId: Int) {
        viewModelScope.launch {
            repository.deletePurchaseById(purchaseId)
        }
    }

    // Helper functions for timeframes
    private fun getStartOfToday(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun getStartOfDaysAgo(days: Int): Long {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -days)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    // --- Copia de Seguridad Online (Opción B) ---
    private val sharedPrefs = application.getSharedPreferences("control_ipb_backup_prefs", android.content.Context.MODE_PRIVATE)

    fun getBackupUrl(): String {
        return sharedPrefs.getString("backup_url", "") ?: ""
    }

    fun saveBackupUrl(url: String) {
        sharedPrefs.edit().putString("backup_url", url.trim()).apply()
    }

    fun backupDatabase(
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val url = getBackupUrl()
        if (url.isBlank()) {
            onError("Por favor, configura la URL del servidor en los ajustes.")
            return
        }

        viewModelScope.launch {
            try {
                val service = BackupApiManager.getService(url)
                val request = SyncRequest(
                    products = allProducts.value,
                    sales = allSales.value,
                    currency_purchases = allPurchases.value,
                    inventory_logs = allLogs.value
                )
                val response = service.syncAll(request)
                if (response.status == "success") {
                    onSuccess(response.message ?: "Copia de seguridad realizada con éxito.")
                } else {
                    onError(response.message ?: "Error al realizar la copia de seguridad.")
                }
            } catch (e: Exception) {
                e.printStackTrace()
                onError("Error de red: ${e.localizedMessage ?: "No se pudo conectar al servidor."}")
            }
        }
    }

    fun restoreDatabase(
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val url = getBackupUrl()
        if (url.isBlank()) {
            onError("Por favor, configura la URL del servidor en los ajustes.")
            return
        }

        viewModelScope.launch {
            try {
                val service = BackupApiManager.getService(url)
                val response = service.getAll()
                if (response.status == "success") {
                    val products = response.products ?: emptyList()
                    val sales = response.sales ?: emptyList()
                    val purchases = response.currency_purchases ?: emptyList()
                    val logs = response.inventory_logs ?: emptyList()

                    // Clear local database and write downloaded data
                    repository.clearProducts()
                    repository.clearSales()
                    repository.clearPurchases()
                    repository.clearLogs()

                    if (products.isNotEmpty()) repository.insertAllProducts(products)
                    if (sales.isNotEmpty()) repository.insertAllSales(sales)
                    if (purchases.isNotEmpty()) repository.insertAllPurchases(purchases)
                    if (logs.isNotEmpty()) repository.insertAllLogs(logs)

                    onSuccess("Información restaurada con éxito desde el servidor.")
                } else {
                    onError(response.message ?: "Error al restaurar la información.")
                }
            } catch (e: Exception) {
                e.printStackTrace()
                onError("Error de red: ${e.localizedMessage ?: "No se pudo conectar al servidor."}")
            }
        }
    }

    // --- Google Drive Backup / Restore ---
    fun getGoogleAccount(): String? {
        return sharedPrefs.getString("google_account_email", null)
    }

    fun saveGoogleAccount(email: String?) {
        if (email == null) {
            sharedPrefs.edit().remove("google_account_email").apply()
        } else {
            sharedPrefs.edit().putString("google_account_email", email.trim()).apply()
        }
    }

    fun backupToGoogleDrive(
        context: android.content.Context,
        email: String,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val request = SyncRequest(
                products = allProducts.value,
                sales = allSales.value,
                currency_purchases = allPurchases.value,
                inventory_logs = allLogs.value
            )
            val result = GoogleDriveBackupHelper.backupToDrive(context, email, request)
            result.fold(
                onSuccess = { msg -> onSuccess(msg) },
                onFailure = { err -> onError("Error al respaldar en Google Drive: ${err.localizedMessage ?: "Desconocido"}") }
            )
        }
    }

    fun restoreFromGoogleDrive(
        context: android.content.Context,
        email: String,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val result = GoogleDriveBackupHelper.restoreFromDrive(context, email)
            result.fold(
                onSuccess = { response ->
                    val products = response.products
                    val sales = response.sales
                    val purchases = response.currency_purchases
                    val logs = response.inventory_logs

                    // Clear local database and write downloaded data
                    repository.clearProducts()
                    repository.clearSales()
                    repository.clearPurchases()
                    repository.clearLogs()

                    if (products.isNotEmpty()) repository.insertAllProducts(products)
                    if (sales.isNotEmpty()) repository.insertAllSales(sales)
                    if (purchases.isNotEmpty()) repository.insertAllPurchases(purchases)
                    if (logs.isNotEmpty()) repository.insertAllLogs(logs)

                    onSuccess("Información restaurada con éxito desde Google Drive.")
                },
                onFailure = { err -> onError("Error al restaurar de Google Drive: ${err.localizedMessage ?: "Desconocido"}") }
            )
        }
    }
}
