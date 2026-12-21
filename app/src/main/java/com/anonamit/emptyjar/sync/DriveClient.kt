package com.anonamit.emptyjar.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Drive returned 401: the access token must be invalidated and refreshed. */
class DriveUnauthorizedException : Exception("Drive access token rejected (401)")

/** Any other Drive HTTP failure. */
class DriveHttpException(val code: Int, val body: String) :
    Exception("Drive request failed with HTTP $code")

/**
 * Minimal Drive REST v3 client over OkHttp for the single backup file in
 * the app's private appDataFolder. All calls are suspend + IO.
 */
class DriveClient {

    companion object {
        const val BACKUP_FILE_NAME = "emptyjar-backup.json"
        private const val API_BASE = "https://www.googleapis.com/drive/v3"
        private const val UPLOAD_BASE = "https://www.googleapis.com/upload/drive/v3"
        private val JSON_MEDIA = "application/json; charset=UTF-8".toMediaType()
    }

    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    /** Id of the backup file in appDataFolder, or null if none exists yet. */
    suspend fun findBackupFileId(token: String): String? {
        val url = HttpUrl.Builder()
            .scheme("https")
            .host("www.googleapis.com")
            .addPathSegments("drive/v3/files")
            .addQueryParameter("spaces", "appDataFolder")
            .addQueryParameter("q", "name = '$BACKUP_FILE_NAME' and trashed = false")
            .addQueryParameter("fields", "files(id,name,modifiedTime)")
            .addQueryParameter("pageSize", "10")
            .build()
        val body = execute(
            Request.Builder().url(url).header("Authorization", "Bearer $token").get().build()
        )
        val files = JSONObject(body).optJSONArray("files") ?: return null
        if (files.length() == 0) return null
        return files.optJSONObject(0)?.optString("id")?.takeIf { it.isNotBlank() }
    }

    /** Downloads the backup JSON, or null if the file vanished (404). */
    suspend fun downloadBackup(token: String, fileId: String): String? {
        val request = Request.Builder()
            .url("$API_BASE/files/$fileId?alt=media")
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        return try {
            execute(request)
        } catch (e: DriveHttpException) {
            if (e.code == 404) null else throw e
        }
    }

    /** Creates the backup file in appDataFolder; returns the new file id. */
    suspend fun createBackup(token: String, json: String): String {
        val metadata = JSONObject()
            .put("name", BACKUP_FILE_NAME)
            .put("mimeType", "application/json")
            .put("parents", org.json.JSONArray().put("appDataFolder"))
            .toString()
        val multipart = MultipartBody.Builder()
            .setType("multipart/related".toMediaType())
            .addPart(metadata.toRequestBody(JSON_MEDIA))
            .addPart(json.toRequestBody(JSON_MEDIA))
            .build()
        val request = Request.Builder()
            .url("$UPLOAD_BASE/files?uploadType=multipart&fields=id")
            .header("Authorization", "Bearer $token")
            .post(multipart)
            .build()
        val body = execute(request)
        return JSONObject(body).optString("id").ifBlank {
            throw IOException("Drive create returned no file id")
        }
    }

    /** Replaces the backup file's contents. */
    suspend fun updateBackup(token: String, fileId: String, json: String) {
        val request = Request.Builder()
            .url("$UPLOAD_BASE/files/$fileId?uploadType=media")
            .header("Authorization", "Bearer $token")
            .patch(json.toRequestBody(JSON_MEDIA))
            .build()
        execute(request)
    }

    private suspend fun execute(request: Request): String = withContext(Dispatchers.IO) {
        http.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            when {
                response.isSuccessful -> text
                response.code == 401 -> throw DriveUnauthorizedException()
                else -> throw DriveHttpException(response.code, text.take(300))
            }
        }
    }
}
