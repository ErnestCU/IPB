package com.example.data.network

import com.example.data.entity.Product
import com.example.data.entity.Sale
import com.example.data.entity.CurrencyPurchase
import com.example.data.entity.InventoryLog
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

data class SyncRequest(
    val products: List<Product>,
    val sales: List<Sale>,
    val currency_purchases: List<CurrencyPurchase>,
    val inventory_logs: List<InventoryLog>
)

data class SyncResponse(
    val status: String,
    val message: String? = null,
    val products: List<Product>? = null,
    val sales: List<Sale>? = null,
    val currency_purchases: List<CurrencyPurchase>? = null,
    val inventory_logs: List<InventoryLog>? = null
)

interface BackupApiService {
    @GET("api.php")
    suspend fun getAll(@Query("action") action: String = "get_all"): SyncResponse

    @POST("api.php")
    suspend fun syncAll(
        @Body request: SyncRequest,
        @Query("action") action: String = "sync_all"
    ): SyncResponse
}

object BackupApiManager {
    private var currentUrl: String = ""
    private var cachedService: BackupApiService? = null

    fun getService(baseUrl: String): BackupApiService {
        // Sanitize base URL: must end with '/'
        var formattedUrl = baseUrl.trim()
        if (formattedUrl.isEmpty()) {
            formattedUrl = "https://example.com/" // Fallback
        }
        if (!formattedUrl.endsWith("/")) {
            formattedUrl = "$formattedUrl/"
        }

        // If URL matches, reuse cached service
        if (formattedUrl == currentUrl && cachedService != null) {
            return cachedService!!
        }

        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }

        val okHttpClient = OkHttpClient.Builder()
            .addInterceptor(logging)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()

        val moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()

        val retrofit = Retrofit.Builder()
            .baseUrl(formattedUrl)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()

        val service = retrofit.create(BackupApiService::class.java)
        currentUrl = formattedUrl
        cachedService = service
        return service
    }
}
