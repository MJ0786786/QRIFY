package com.qrify.app.domain

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.util.Locale

object QrImageFactory {
    fun createBitmap(
        content: String,
        size: Int = 384,
        foreground: Int = 0xFF111827.toInt(),
        background: Int = 0xFFFFFFFF.toInt(),
        correction: ErrorCorrectionLevel = ErrorCorrectionLevel.H
    ): Bitmap {
        require(content.isNotBlank() && content.length <= 3_000) { "QR content is empty or too long" }
        require(size in 192..1024) { "QR size must be between 192 and 1024" }
        require(foreground != background) { "QR foreground and background must differ" }
        val hints = mapOf(EncodeHintType.ERROR_CORRECTION to correction, EncodeHintType.MARGIN to 4)
        val matrix = MultiFormatWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints)
        val pixels = IntArray(matrix.width * matrix.height)
        for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
            pixels[y * matrix.width + x] = if (matrix[x, y]) foreground else background
        }
        return Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, matrix.width, 0, 0, matrix.width, matrix.height)
        }
    }

    fun overlayLogo(qr: Bitmap, logo: Bitmap): Bitmap {
        val output = qr.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(output)
        val side = (qr.width * 0.18f).toInt().coerceAtLeast(32)
        val left = (qr.width - side) / 2f
        val top = (qr.height - side) / 2f
        val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
        canvas.drawRoundRect(RectF(left - 8, top - 8, left + side + 8, top + side + 8), 14f, 14f, white)
        val scaled = Bitmap.createScaledBitmap(logo, side, side, true)
        canvas.drawBitmap(scaled, left, top, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        if (scaled !== logo && !scaled.isRecycled) scaled.recycle()
        return output
    }

    fun createSvg(content: String, foreground: Int, background: Int, correction: ErrorCorrectionLevel = ErrorCorrectionLevel.H): String {
        require(content.isNotBlank() && content.length <= 3_000)
        val matrix = MultiFormatWriter().encode(
            content, BarcodeFormat.QR_CODE, 1, 1,
            mapOf(EncodeHintType.ERROR_CORRECTION to correction, EncodeHintType.MARGIN to 4)
        )
        val fg = String.format(Locale.US, "#%06X", foreground and 0xFFFFFF)
        val bg = String.format(Locale.US, "#%06X", background and 0xFFFFFF)
        val path = StringBuilder()
        for (y in 0 until matrix.height) {
            var x = 0
            while (x < matrix.width) {
                if (!matrix[x, y]) { x++; continue }
                val start = x
                while (x < matrix.width && matrix[x, y]) x++
                path.append('M').append(start).append(' ').append(y).append('h').append(x - start).append("v1h-").append(x - start).append("z")
            }
        }
        return "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 ${matrix.width} ${matrix.height}\" shape-rendering=\"crispEdges\"><rect width=\"100%\" height=\"100%\" fill=\"$bg\"/><path d=\"$path\" fill=\"$fg\"/></svg>"
    }
}
