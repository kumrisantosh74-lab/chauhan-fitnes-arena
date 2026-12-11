package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class ExportedQrPoster(
    val fileUri: Uri,
    val displayLocation: String
)

object QrPosterExporter {

    suspend fun exportQrPoster(
        context: Context,
        url: String = BarcodeQrEncoder.ARENA_APP_URL,
        saveToPublicGallery: Boolean
    ): Result<ExportedQrPoster> = withContext(Dispatchers.IO) {
        try {
            val matrix = BarcodeQrEncoder.encodeQr(url)
            val bitmap = renderBrandedPosterBitmap(matrix, url)

            val cacheDir = File(context.cacheDir, "qr_codes").apply { if (!exists()) mkdirs() }
            val fileName = "ChauhanFitnessArena_AppQR.png"
            val cacheFile = File(cacheDir, fileName)
            FileOutputStream(cacheFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }

            var displayLocation = "App Cache (${cacheFile.name})"
            if (saveToPublicGallery && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, "ChauhanFitnessArena_AppQR_${System.currentTimeMillis()}.png")
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/ChauhanFitnessArena")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val imageUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                if (imageUri != null) {
                    resolver.openOutputStream(imageUri)?.use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(imageUri, values, null, null)
                    displayLocation = "Pictures/ChauhanFitnessArena"
                }
            }

            bitmap.recycle()

            val providerUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                cacheFile
            )
            Result.success(ExportedQrPoster(providerUri, displayLocation))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun launchShareQrPoster(context: Context, uri: Uri, url: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Chauhan Fitness Arena — App Link QR")
            putExtra(
                Intent.EXTRA_TEXT,
                "Scan this QR code or open the link to launch Chauhan Fitness Arena:\n$url"
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Share Chauhan Fitness Arena QR Code")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    private fun renderBrandedPosterBitmap(matrix: BarcodeQrEncoder.QrMatrix, url: String): Bitmap {
        val width = 1080
        val height = 1320
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Deep matte black background
        canvas.drawColor(Color.parseColor("#0B0B0B"))

        // Dark charcoal card with vibrant gym red border
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#171717")
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF2020")
            style = Paint.Style.STROKE
            strokeWidth = 5f
        }
        val cardRect = RectF(48f, 48f, width - 48f, height - 48f)
        canvas.drawRoundRect(cardRect, 44f, 44f, cardPaint)
        canvas.drawRoundRect(cardRect, 44f, 44f, borderPaint)

        // Header text
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFFFFF")
            textSize = 48f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("CHAUHAN FITNESS ARENA", width / 2f, 152f, titlePaint)

        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9AA5B8")
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.14f
        }
        canvas.drawText("SCAN QR TO OPEN APP", width / 2f, 204f, subtitlePaint)

        // Pure white quiet-zone container for crisp scanning
        val qrCardSize = 840f
        val qrCardLeft = (width - qrCardSize) / 2f
        val qrCardTop = 256f
        val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawRoundRect(
            RectF(qrCardLeft, qrCardTop, qrCardLeft + qrCardSize, qrCardTop + qrCardSize),
            36f,
            36f,
            whitePaint
        )

        // Integer-aligned QR modules with >= 4 modules quiet zone
        val quietModules = 4
        val totalModules = matrix.size + quietModules * 2
        val modulePx = (qrCardSize / totalModules).toInt().coerceAtLeast(1)
        val gridPx = modulePx * matrix.size
        val startX = ((width - gridPx) / 2f).toInt()
        val startY = (qrCardTop + (qrCardSize - gridPx) / 2f).toInt()

        val darkPaint = Paint().apply {
            color = Color.BLACK
            isAntiAlias = false
        }
        for (r in 0 until matrix.size) {
            for (c in 0 until matrix.size) {
                if (matrix.get(r, c)) {
                    val left = (startX + c * modulePx).toFloat()
                    val top = (startY + r * modulePx).toFloat()
                    canvas.drawRect(left, top, left + modulePx, top + modulePx, darkPaint)
                }
            }
        }

        // Footer link & credits
        val linkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF5252")
            textSize = 21f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
        val mid = url.length / 2
        val splitIndex = url.indexOf('?', startIndex = 0).takeIf { it > 0 } ?: mid
        canvas.drawText(url.substring(0, splitIndex), width / 2f, 1160f, linkPaint)
        canvas.drawText(url.substring(splitIndex), width / 2f, 1192f, linkPaint)

        val creditsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B6B6C0")
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Owner: Mr. Anku Chauhan  ·  Manager: Kartik Sharma", width / 2f, 1244f, creditsPaint)

        return bitmap
    }
}
