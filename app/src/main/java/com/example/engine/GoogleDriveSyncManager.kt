package com.example.engine

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

sealed interface DriveSyncStatus {
  object Idle : DriveSyncStatus
  object Syncing : DriveSyncStatus
  data class Synced(val lastSyncTime: Long, val fileId: String?) : DriveSyncStatus
  data class Error(val message: String) : DriveSyncStatus
}

class GoogleDriveSyncManager(private val context: Context) {
  private val client = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(20, TimeUnit.SECONDS)
    .build()

  companion object {
    private const val TAG = "DriveSyncManager"
    const val BACKUP_FILE_NAME = "DocAssist_Encrypted_Backup.pvault"
    private const val DRIVE_FILES_API = "https://www.googleapis.com/drive/v3/files"
    private const val DRIVE_UPLOAD_API = "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart"
  }

  suspend fun uploadToGoogleDrive(
    encryptedContent: String,
    accessToken: String?
  ): Result<String> = withContext(Dispatchers.IO) {
    try {
      val localFile = File(context.filesDir, BACKUP_FILE_NAME)
      localFile.writeText(encryptedContent, Charsets.UTF_8)
    } catch (e: Exception) {
      Log.e(TAG, "Failed to write local backup cache", e)
    }

    if (accessToken.isNullOrBlank()) {
      return@withContext Result.success("Saved to local encrypted Drive cache. Sign in to push directly to cloud.")
    }

    try {
      val existingFileId = findExistingDriveBackup(accessToken)

      if (existingFileId != null) {
        val updateUrl = "https://www.googleapis.com/upload/drive/v3/files/$existingFileId?uploadType=media"
        val requestBody = encryptedContent.toRequestBody("application/json".toMediaType())
        val request = Request.Builder()
          .url(updateUrl)
          .patch(requestBody)
          .addHeader("Authorization", "Bearer $accessToken")
          .build()

        client.newCall(request).execute().use { response ->
          if (response.isSuccessful) {
            Result.success(existingFileId)
          } else {
            Result.failure(Exception("Drive upload failed with HTTP ${response.code}"))
          }
        }
      } else {
        val metadataJson = JSONObject().apply {
          put("name", BACKUP_FILE_NAME)
          put("mimeType", "application/json")
          put("description", "DocAssist AI AES-256 Encrypted Cloud Backup")
        }.toString()

        val multipartBody = MultipartBody.Builder()
          .setType(MultipartBody.FORM)
          .addFormDataPart(
            "metadata",
            null,
            metadataJson.toRequestBody("application/json; charset=UTF-8".toMediaType())
          )
          .addFormDataPart(
            "file",
            BACKUP_FILE_NAME,
            encryptedContent.toRequestBody("application/json; charset=UTF-8".toMediaType())
          )
          .build()

        val request = Request.Builder()
          .url(DRIVE_UPLOAD_API)
          .post(multipartBody)
          .addHeader("Authorization", "Bearer $accessToken")
          .build()

        client.newCall(request).execute().use { response ->
          if (response.isSuccessful) {
            val responseBody = response.body?.string() ?: ""
            val json = JSONObject(responseBody)
            val fileId = json.optString("id", "uploaded")
            Result.success(fileId)
          } else {
            Result.failure(Exception("Drive creation failed with HTTP ${response.code}"))
          }
        }
      }
    } catch (e: Exception) {
      Log.e(TAG, "Error syncing to Google Drive", e)
      Result.failure(e)
    }
  }

  suspend fun downloadFromGoogleDrive(accessToken: String?): Result<String> = withContext(Dispatchers.IO) {
    if (accessToken.isNullOrBlank()) {
      val localFile = File(context.filesDir, BACKUP_FILE_NAME)
      return@withContext if (localFile.exists()) {
        Result.success(localFile.readText(Charsets.UTF_8))
      } else {
        Result.failure(Exception("No Drive token and no local snapshot found."))
      }
    }

    try {
      val fileId = findExistingDriveBackup(accessToken)
        ?: return@withContext Result.failure(Exception("No DocAssist backup found in your Google Drive."))

      val downloadUrl = "$DRIVE_FILES_API/$fileId?alt=media"
      val request = Request.Builder()
        .url(downloadUrl)
        .get()
        .addHeader("Authorization", "Bearer $accessToken")
        .build()

      client.newCall(request).execute().use { response ->
        if (response.isSuccessful) {
          val content = response.body?.string() ?: ""
          Result.success(content)
        } else {
          Result.failure(Exception("Failed to download from Drive: HTTP ${response.code}"))
        }
      }
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  private suspend fun findExistingDriveBackup(accessToken: String): String? = withContext(Dispatchers.IO) {
    try {
      val query = "name='$BACKUP_FILE_NAME' and trashed=false"
      val url = "$DRIVE_FILES_API?q=${java.net.URLEncoder.encode(query, "UTF-8")}&fields=files(id,name,modifiedTime)"
      val request = Request.Builder()
        .url(url)
        .get()
        .addHeader("Authorization", "Bearer $accessToken")
        .build()

      client.newCall(request).execute().use { response ->
        if (response.isSuccessful) {
          val body = response.body?.string() ?: return@withContext null
          val json = JSONObject(body)
          val files = json.optJSONArray("files")
          if (files != null && files.length() > 0) {
            return@withContext files.getJSONObject(0).optString("id", null)
          }
        }
      }
      null
    } catch (e: Exception) {
      null
    }
  }
}
