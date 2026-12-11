package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.model.PaymentEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class GeneratedReceiptResult(
    val fileUri: Uri,
    val savedDisplayLocation: String
)

object ReceiptPdfGenerator {
    suspend fun generateAndSaveReceipt(
        context: Context,
        payment: PaymentEntity
    ): Result<GeneratedReceiptResult> = withContext(Dispatchers.IO) {
        try {
            val document = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = document.startPage(pageInfo)
            drawReceiptPage(page.canvas, payment)
            document.finishPage(page)

            val safeReceipt = payment.receiptNumber.replace(Regex("[^A-Za-z0-9_-]"), "")
            val fileName = "${safeReceipt}.pdf"

            // Always write a copy to app cache for FileProvider sharing/viewing
            val cacheDir = File(context.cacheDir, "receipts").apply { if (!exists()) mkdirs() }
            val cacheFile = File(cacheDir, fileName)
            FileOutputStream(cacheFile).use { out ->
                document.writeTo(out)
            }

            // On Android 10+ (API 29+), also save directly into public Downloads/ChauhanFitnessArena without storage permissions
            var displayLocation = "App Receipts (${cacheFile.name})"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/ChauhanFitnessArena")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val downloadUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (downloadUri != null) {
                    resolver.openOutputStream(downloadUri)?.use { out ->
                        cacheFile.inputStream().use { input -> input.copyTo(out) }
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(downloadUri, values, null, null)
                    displayLocation = "Downloads/ChauhanFitnessArena/$fileName"
                }
            }

            document.close()

            val providerUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                cacheFile
            )
            Result.success(GeneratedReceiptResult(providerUri, displayLocation))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun launchShareReceipt(context: Context, uri: Uri, receiptNumber: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Chauhan Fitness Arena Receipt - $receiptNumber")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Share or Save Receipt $receiptNumber")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    private fun drawReceiptPage(canvas: Canvas, payment: PaymentEntity) {
        val bgPaint = Paint().apply { color = Color.parseColor("#0B0D11") }
        canvas.drawRect(0f, 0f, 595f, 842f, bgPaint)

        val headerBandPaint = Paint().apply { color = Color.parseColor("#181E29") }
        canvas.drawRect(36f, 40f, 559f, 168f, headerBandPaint)

        val goldAccentPaint = Paint().apply {
            color = Color.parseColor("#F5B731")
            strokeWidth = 3f
        }
        canvas.drawLine(36f, 40f, 559f, 40f, goldAccentPaint)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5B731")
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("CHAUHAN FITNESS ARENA", 56f, 82f, brandPaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#96A1B3")
            textSize = 11f
        }
        canvas.drawText("OFFICIAL MEMBERSHIP FEE RECEIPT", 56f, 104f, subPaint)
        canvas.drawText("Owner: Mr. Anku Chauhan  |  Manager: Kartik Sharma", 56f, 124f, subPaint)

        val receiptBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5F3EE")
            textSize = 13f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("Receipt #: ${payment.receiptNumber}", 56f, 150f, receiptBadgePaint)

        val cardPaint = Paint().apply { color = Color.parseColor("#141923") }
        canvas.drawRect(36f, 192f, 559f, 620f, cardPaint)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#96A1B3")
            textSize = 12f
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5F3EE")
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val dividerPaint = Paint().apply {
            color = Color.parseColor("#252E3F")
            strokeWidth = 1f
        }

        val rows = listOf(
            "Member ID" to payment.memberId,
            "Member Name" to payment.memberName,
            "Membership Plan" to payment.planName,
            "Billing Period" to "${ArenaFormatters.formatDate(payment.periodStartDate)} — ${ArenaFormatters.formatDate(payment.periodEndDate)}",
            "Payment Date" to ArenaFormatters.formatDateTime(payment.paymentDate),
            "Payment Method" to payment.paymentMethod.replace("_", " "),
            "Transaction Ref" to payment.transactionRef,
            "Payment Status" to payment.paymentStatus.replace("_", " "),
            "Recorded By" to "${payment.recordedByName} (${payment.recordedByRole})"
        )

        var y = 232f
        rows.forEach { (label, value) ->
            canvas.drawText(label, 56f, y, labelPaint)
            canvas.drawText(value, 220f, y, valuePaint)
            canvas.drawLine(56f, y + 14f, 539f, y + 14f, dividerPaint)
            y += 40f
        }

        val amountBoxPaint = Paint().apply { color = Color.parseColor("#3A2B07") }
        canvas.drawRect(36f, 640f, 559f, 725f, amountBoxPaint)
        canvas.drawText("TOTAL AMOUNT PAID (INR)", 56f, 672f, Paint(labelPaint).apply {
            color = Color.parseColor("#FFE5A0")
            textSize = 12f
        })
        val amountValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5B731")
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(ArenaFormatters.formatInr(payment.amountInr), 56f, 708f, amountValuePaint)

        val statusPaidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#18D688")
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("VERIFIED & PAID", 405f, 694f, statusPaidPaint)

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7588")
            textSize = 10.5f
        }
        canvas.drawText("Chauhan Fitness Arena · Digitally generated receipt · No signature required.", 56f, 775f, footerPaint)
    }
}
