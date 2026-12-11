package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

object PhotoStorageHelper {
    suspend fun saveMemberPhoto(context: Context, memberKey: String, sourceUri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val photosDir = File(context.filesDir, "member_photos")
                if (!photosDir.exists()) photosDir.mkdirs()

                val safeKey = memberKey.replace(Regex("[^A-Za-z0-9_-]"), "")
                val destFile = File(photosDir, "${safeKey}_${System.currentTimeMillis()}.jpg")

                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    val original = BitmapFactory.decodeStream(input)
                        ?: return@withContext Result.failure(IllegalArgumentException("Unable to decode selected image"))
                    val scaled = scaleBitmap(original, maxDimension = 640)
                    FileOutputStream(destFile).use { out ->
                        scaled.compress(Bitmap.CompressFormat.JPEG, 86, out)
                    }
                    if (scaled !== original) scaled.recycle()
                    original.recycle()
                } ?: return@withContext Result.failure(IllegalStateException("Could not read selected image"))

                Result.success(destFile.absolutePath)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun encodeThumbnailBase64(photoPath: String?): String? {
        if (photoPath.isNullOrBlank()) return null
        return try {
            val file = File(photoPath)
            if (!file.exists()) return null
            val decoded = BitmapFactory.decodeFile(file.absolutePath) ?: return null
            val thumb = scaleBitmap(decoded, maxDimension = 128)
            val baos = ByteArrayOutputStream()
            thumb.compress(Bitmap.CompressFormat.JPEG, 72, baos)
            if (thumb !== decoded) thumb.recycle()
            decoded.recycle()
            val bytes = baos.toByteArray()
            if (bytes.size > 40_000) return null
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    fun decodeThumbnailBitmap(base64: String?): Bitmap? {
        if (base64.isNullOrBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleBitmap(source: Bitmap, maxDimension: Int): Bitmap {
        val width = source.width
        val height = source.height
        if (width <= maxDimension && height <= maxDimension) return source
        val ratio = width.toFloat() / height.toFloat()
        val targetW: Int
        val targetH: Int
        if (width >= height) {
            targetW = maxDimension
            targetH = (maxDimension / ratio).toInt().coerceAtLeast(1)
        } else {
            targetH = maxDimension
            targetW = (maxDimension * ratio).toInt().coerceAtLeast(1)
        }
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }
}
