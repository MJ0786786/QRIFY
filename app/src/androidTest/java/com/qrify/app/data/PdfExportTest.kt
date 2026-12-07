package com.qrify.app.data

import android.content.Context
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PdfExportTest {
    @Test fun nativeA4ExporterWritesPdfBytesToSharedUri() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val directory = File(context.cacheDir, "shared").apply { mkdirs() }
        val output = File(directory, "test-qrify.pdf")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", output)
        Exporters.writePdf(context, uri, listOf(Exporters.PdfItem("Test QR", "https://example.com")))
        val bytes = output.readBytes()
        assertTrue(bytes.size > 500)
        assertTrue(String(bytes.take(5).toByteArray(), Charsets.US_ASCII).startsWith("%PDF-"))
        output.delete()
    }
}
