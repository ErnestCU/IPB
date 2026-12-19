package com.example.utils

import android.accounts.Account
import android.content.Context
import com.example.data.network.SyncRequest
import com.google.android.gms.auth.GoogleAuthUtil
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

object GoogleDriveBackupHelper {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val syncRequestAdapter = moshi.adapter(SyncRequest::class.java)

    data class DriveFile(val id: String, val name: String)
    data class DriveSearchResponse(val files: List<DriveFile>)

    private val searchResponseAdapter = moshi.adapter(DriveSearchResponse::class.java)

    // Retrieve OAuth Access Token
    suspend fun getAccessToken(context: Context, email: String): String? {
        return withContext(Dispatchers.IO) {
            try {
                val scope = "oauth2:https://www.googleapis.com/auth/drive.file"
                GoogleAuthUtil.getToken(context, Account(email, "com.google"), scope)
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }
    }

    // Backup to Google Drive (Save or update)
    suspend fun backupToDrive(
        context: Context,
        email: String,
        data: SyncRequest
    ): Result<String> {
        return withContext(Dispatchers.IO) {
            try {
                val token = getAccessToken(context, email)
                    ?: return@withContext Result.failure(Exception("No se pudo obtener el token de acceso de Google."))

                val fileId = findBackupFile(token)

                val jsonContent = syncRequestAdapter.toJson(data)

                if (fileId != null) {
                    // Update existing backup
                    val updateUrl = "https://www.googleapis.com/upload/drive/v3/files/$fileId?uploadType=media"
                    val requestBody = jsonContent.toRequestBody("application/json".toMediaType())
                    val request = Request.Builder()
                        .url(updateUrl)
                        .patch(requestBody)
                        .addHeader("Authorization", "Bearer $token")
                        .build()

                    client.newCall(request).execute().use { response ->
                        if (response.isSuccessful) {
                            Result.success("Copia de seguridad actualizada correctamente en Google Drive.")
                        } else {
                            Result.failure(Exception("Error al actualizar archivo: Código ${response.code}"))
                        }
                    }
                } else {
                    // Create new backup
                    val createUrl = "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart"
                    val boundary = "foo_boundary"
                    val metadata = "{\"name\":\"control_ipb_backup.json\"}"
                    
                    val bodyContent = buildString {
                        append("--$boundary\r\n")
                        append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                        append(metadata)
                        append("\r\n--$boundary\r\n")
                        append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                        append(jsonContent)
                        append("\r\n--$boundary--\r\n")
                    }

                    val requestBody = bodyContent.toRequestBody("multipart/related; boundary=$boundary".toMediaType())
                    val request = Request.Builder()
                        .url(createUrl)
                        .post(requestBody)
                        .addHeader("Authorization", "Bearer $token")
                        .build()

                    client.newCall(request).execute().use { response ->
                        if (response.isSuccessful) {
                            Result.success("Copia de seguridad creada correctamente en Google Drive.")
                        } else {
                            Result.failure(Exception("Error al crear archivo: Código ${response.code}"))
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                Result.failure(e)
            }
        }
    }

    // Restore from Google Drive
    suspend fun restoreFromDrive(
        context: Context,
        email: String
    ): Result<SyncRequest> {
        return withContext(Dispatchers.IO) {
            try {
                val token = getAccessToken(context, email)
                    ?: return@withContext Result.failure(Exception("No se pudo obtener el token de acceso de Google."))

                val fileId = findBackupFile(token)
                    ?: return@withContext Result.failure(Exception("No se encontró ningún archivo de copia de seguridad en tu Google Drive."))

                val downloadUrl = "https://www.googleapis.com/drive/v3/files/$fileId?alt=media"
                val request = Request.Builder()
                    .url(downloadUrl)
                    .get()
                    .addHeader("Authorization", "Bearer $token")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val bodyString = response.body?.string()
                        if (bodyString.isNullOrEmpty()) {
                            return@withContext Result.failure(Exception("La copia de seguridad está vacía."))
                        }
                        val syncRequest = syncRequestAdapter.fromJson(bodyString)
                        if (syncRequest != null) {
                            Result.success(syncRequest)
                        } else {
                            Result.failure(Exception("No se pudo parsear el archivo de copia de seguridad."))
                        }
                    } else {
                        Result.failure(Exception("Error al descargar: Código ${response.code}"))
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                Result.failure(e)
            }
        }
    }

    // Find the backup file ID on Google Drive
    private fun findBackupFile(token: String): String? {
        val queryUrl = "https://www.googleapis.com/drive/v3/files?q=name='control_ipb_backup.json' and trashed=false&fields=files(id,name)"
        val request = Request.Builder()
            .url(queryUrl)
            .get()
            .addHeader("Authorization", "Bearer $token")
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val bodyString = response.body?.string() ?: return null
                    val searchResult = searchResponseAdapter.fromJson(bodyString)
                    return searchResult?.files?.firstOrNull()?.id
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return null
    }
}
