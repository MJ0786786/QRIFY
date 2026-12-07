package com.qrify.app.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.qrify.app.domain.QrImageFactory
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Exporters {
    data class PdfItem(val title: String, val content: String)

    fun writeBitmap(context: Context, uri: Uri, bitmap: Bitmap, format: Bitmap.CompressFormat) {
        context.contentResolver.openOutputStream(uri, "wt").use { stream ->
            requireNotNull(stream) { "Could not open selected destination" }
            bitmap.compress(format, if (format == Bitmap.CompressFormat.JPEG) 94 else 100, stream)
            stream.flush()
        }
    }

    fun writeSvg(context: Context, uri: Uri, svg: String) {
        context.contentResolver.openOutputStream(uri, "wt").use { stream ->
            requireNotNull(stream) { "Could not open selected destination" }
            stream.write(svg.toByteArray(Charsets.UTF_8))
            stream.flush()
        }
    }

    fun writePdf(context: Context, uri: Uri, items: List<PdfItem>) {
        require(items.isNotEmpty()) { "No QR codes to export" }
        val document = PdfDocument()
        try {
            val perPage = 6
            items.chunked(perPage).forEachIndexed { pageIndex, pageItems ->
                val info = PdfDocument.PageInfo.Builder(595, 842, pageIndex + 1).create()
                val page = document.startPage(info)
                val canvas = page.canvas
                canvas.drawColor(android.graphics.Color.WHITE)
                val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.rgb(22, 26, 33); textSize = 22f; typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
                }
                val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.DKGRAY; textSize = 11f }
                canvas.drawText("QRIFY  ·  Scan. Create. Pay.", 40f, 52f, titlePaint)
                canvas.drawText("Generated locally · ${pageIndex + 1}/${(items.size + perPage - 1) / perPage}", 40f, 72f, bodyPaint)
                val cellW = 255f
                val cellH = 235f
                pageItems.forEachIndexed { index, item ->
                    val col = index % 2
                    val row = index / 2
                    val left = 42f + col * 270f
                    val top = 105f + row * 240f
                    val qr = QrImageFactory.createBitmap(item.content, 384, correction = ErrorCorrectionLevel.H)
                    val size = 150f
                    val destination = RectF(left + (cellW - size) / 2f, top + 4f, left + (cellW + size) / 2f, top + 154f)
                    canvas.drawBitmap(qr, null, destination, Paint(Paint.FILTER_BITMAP_FLAG))
                    qr.recycle()
                    val label = item.title.take(36)
                    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.BLACK; textSize = 12f; typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
                    }
                    canvas.drawText(label, left + 8f, top + 177f, labelPaint)
                    canvas.drawText(item.content.take(64).replace('\n', ' '), left + 8f, top + 195f, bodyPaint)
                }
                document.finishPage(page)
            }
            context.contentResolver.openOutputStream(uri, "wt").use { output ->
                requireNotNull(output) { "Could not open selected destination" }
                document.writeTo(output)
            }
        } finally {
            document.close()
        }
    }

    fun writeHistoryCsv(context: Context, uri: Uri, records: List<QrRecord>) {
        context.contentResolver.openOutputStream(uri, "wt").use { output ->
            requireNotNull(output) { "Could not open selected destination" }
            output.write("title,kind,format,created_at,favourite,content\r\n".toByteArray(Charsets.UTF_8))
            val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US)
            records.forEach { record ->
                val line = listOf(record.title, record.kind, record.format, format.format(Date(record.createdAt)), record.favourite.toString(), record.content)
                    .joinToString(",") { csv(it) } + "\r\n"
                output.write(line.toByteArray(Charsets.UTF_8))
            }
            output.flush()
        }
    }

    fun shareBitmap(context: Context, bitmap: Bitmap) {
        val directory = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(directory, "qrify-${System.currentTimeMillis()}.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val contentUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share QR code"))
    }

    fun shareText(context: Context, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Share code"))
    }

    private fun csv(value: String): String = "\"${value.replace("\"", "\"\"").replace("\r", " ").replace("\n", " ")}\""
}
