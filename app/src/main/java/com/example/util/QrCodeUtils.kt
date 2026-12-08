package com.example.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import com.example.data.model.Cow
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

data class ParsedCowQr(
    val cowDocId: String?,
    val cowCode: String?
)

object QrCodeUtils {

    /**
     * Generates a safe QR payload containing only the cow identifier/profile route.
     * Never embeds medical or financial data.
     */
    fun buildCowQrPayload(cow: Cow): String {
        val encodedCode = Uri.encode(cow.cowCode)
        val encodedId = Uri.encode(cow.id)
        return "https://gaumitra.app/cow?code=$encodedCode&id=$encodedId"
    }

    fun parseCowQrPayload(raw: String): ParsedCowQr {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ParsedCowQr(null, null)

        if (trimmed.startsWith("http://") || trimmed.startsWith("https://") || trimmed.startsWith("gaumitra://")) {
            return try {
                val uri = Uri.parse(trimmed)
                val code = uri.getQueryParameter("code")?.trim()?.takeIf { it.isNotBlank() }
                val id = uri.getQueryParameter("id")?.trim()?.takeIf { it.isNotBlank() }
                val lastSegment = uri.lastPathSegment?.takeIf {
                    it.isNotBlank() && !it.equals("cow", ignoreCase = true)
                }
                ParsedCowQr(
                    cowDocId = id,
                    cowCode = code ?: lastSegment
                )
            } catch (_: Exception) {
                ParsedCowQr(null, trimmed)
            }
        }

        if (trimmed.startsWith("GM_COW:", ignoreCase = true)) {
            val parts = trimmed.split(":")
            return ParsedCowQr(
                cowDocId = parts.getOrNull(1)?.takeIf { it.isNotBlank() },
                cowCode = parts.getOrNull(2)?.takeIf { it.isNotBlank() }
            )
        }

        return ParsedCowQr(cowDocId = null, cowCode = trimmed)
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
        if (content.isBlank()) return null
        return try {
            val hints = mapOf(
                EncodeHintType.MARGIN to 1
            )
            val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val width = bitMatrix.width
            val height = bitMatrix.height
            val pixels = IntArray(width * height)
            val darkGreen = Color.rgb(16, 62, 20)
            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    pixels[offset + x] = if (bitMatrix[x, y]) darkGreen else Color.WHITE
                }
            }
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, width, 0, 0, width, height)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun createPrintableCollarTagBitmap(cow: Cow, farmName: String): Bitmap {
        val width = 760
        val height = 960
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Warm cream background
        canvas.drawColor(Color.rgb(250, 248, 242))

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(27, 94, 32)
            style = Paint.Style.STROKE
            strokeWidth = 10f
        }
        canvas.drawRoundRect(RectF(20f, 20f, width - 20f, height - 20f), 36f, 36f, borderPaint)

        // Header banner
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(27, 94, 32)
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(RectF(36f, 36f, width - 36f, 175f), 24f, 24f, headerPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("GAU MITRA", width / 2f, 102f, titlePaint)

        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(220, 239, 217)
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(farmName.ifBlank { "Smart Dairy Management" }, width / 2f, 146f, subtitlePaint)

        // White QR container
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(RectF(110f, 210f, width - 110f, 710f), 28f, 28f, cardPaint)

        val qrBitmap = generateQrBitmap(buildCowQrPayload(cow), 460)
        if (qrBitmap != null) {
            canvas.drawBitmap(qrBitmap, (width - 460f) / 2f, 230f, null)
        }

        // Cow ID Pill & Name
        val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(27, 94, 32)
            textSize = 54f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(cow.cowCode, width / 2f, 790f, codePaint)

        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(26, 31, 24)
            textSize = 40f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(cow.name, width / 2f, 848f, namePaint)

        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(83, 91, 78)
            textSize = 26f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("${cow.breed} • ${cow.gender} • Collar Tag", width / 2f, 896f, metaPaint)

        return bitmap
    }
}
