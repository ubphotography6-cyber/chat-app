package com.example.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.InputStream

/**
 * Optional Cloudinary unsigned upload client.
 * Reads CLOUDINARY_CLOUD_NAME / CLOUDINARY_UPLOAD_PRESET from Gradle BuildConfig if declared
 * in `.env` via AI Studio Secrets; otherwise falls back cleanly to the selected content URI
 * so the Android Photo Picker still works locally without failing.
 */
object CloudinaryUploader {
    private val httpClient = OkHttpClient()

    private fun readBuildConfigField(name: String): String = try {
        val clazz = Class.forName("com.example.BuildConfig")
        clazz.getField(name).get(null) as? String ?: ""
    } catch (_: Exception) {
        ""
    }

    val isConfigured: Boolean
        get() = readBuildConfigField("CLOUDINARY_CLOUD_NAME").isNotBlank() &&
            readBuildConfigField("CLOUDINARY_UPLOAD_PRESET").isNotBlank()

    suspend fun uploadImageUri(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        val cloudName = readBuildConfigField("CLOUDINARY_CLOUD_NAME")
        val preset = readBuildConfigField("CLOUDINARY_UPLOAD_PRESET")
        if (cloudName.isBlank() || preset.isBlank()) {
            return@withContext uri.toString()
        }

        val bytes = context.contentResolver.openInputStream(uri)?.use(InputStream::readBytes)
            ?: return@withContext uri.toString()

        val requestBody = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("upload_preset", preset)
            .addFormDataPart(
                "file",
                "photo_${System.currentTimeMillis()}.jpg",
                bytes.toRequestBody("image/*".toMediaTypeOrNull()),
            )
            .build()

        val request = Request.Builder()
            .url("https://api.cloudinary.com/v1_1/$cloudName/image/upload")
            .post(requestBody)
            .build()

        try {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext uri.toString()
                val body = response.body?.string().orEmpty()
                val secureUrl = JSONObject(body).optString("secure_url")
                secureUrl.ifBlank { uri.toString() }
            }
        } catch (_: Exception) {
            uri.toString()
        }
    }
}
