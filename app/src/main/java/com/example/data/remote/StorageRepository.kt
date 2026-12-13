package com.example.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.storage.storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID

class StorageRepository(private val context: Context) {

    suspend fun uploadImage(uri: Uri, folder: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val bytes = compressUriToJpeg(uri)
                ?: return@withContext Result.failure(IllegalArgumentException("Unable to read selected image"))
            val filename = "${UUID.randomUUID()}.jpg"
            val storageRef = Firebase.storage.reference.child("musafir_bikers/$folder/$filename")
            storageRef.putBytes(bytes).await()
            val downloadUrl = storageRef.downloadUrl.await().toString()
            Result.success(downloadUrl)
        } catch (e: Exception) {
            Log.e("StorageRepository", "Image upload failed for folder=$folder", e)
            Result.failure(e)
        }
    }

    private fun compressUriToJpeg(uri: Uri): ByteArray? {
        val resolver = context.applicationContext.contentResolver
        val original = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        } ?: return null

        val maxDim = 1280
        val width = original.width
        val height = original.height
        val scaled = if (width > maxDim || height > maxDim) {
            val ratio = minOf(maxDim.toFloat() / width, maxDim.toFloat() / height)
            val newW = (width * ratio).toInt().coerceAtLeast(1)
            val newH = (height * ratio).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(original, newW, newH, true).also {
                if (it != original) original.recycle()
            }
        } else {
            original
        }

        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
        scaled.recycle()
        return out.toByteArray()
    }
}
