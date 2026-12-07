package com.qrify.app.domain

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.Result
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QrDomainTest {
    @Test fun generatedQrRoundTripsThroughIndependentZxingDecoder() {
        val payload = "https://example.com/qrify?hello=world"
        val matrix = com.google.zxing.qrcode.QRCodeWriter().encode(
            payload, BarcodeFormat.QR_CODE, 512, 512,
            mapOf(com.google.zxing.EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H, com.google.zxing.EncodeHintType.MARGIN to 4)
        )
        val pixels = IntArray(matrix.width * matrix.height) { i ->
            val x = i % matrix.width
            val y = i / matrix.width
            if (matrix[x, y]) 0xFF111827.toInt() else 0xFFFFFFFF.toInt()
        }
        val source = RGBLuminanceSource(matrix.width, matrix.height, pixels)
        val decoded: Result = MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(source)))
        assertEquals(payload, decoded.text)
    }

    @Test fun upiParsingExtractsOnlyValidatedPaymentFields() {
        val payment = UpiParser.parse("upi://pay?pa=merchant%40bank&pn=Tea%20Shop&am=42.50&cu=INR&tn=Lunch")
        assertNotNull(payment)
        assertEquals("merchant@bank", payment!!.payeeVpa)
        assertEquals("Tea Shop", payment.payeeName)
        assertEquals("42.50", payment.amount)
        assertEquals("INR", payment.currency)
        assertEquals("Lunch", payment.note)
    }

    @Test fun upiRejectsWrongSchemeDuplicateFieldsInvalidAmountsAndVpas() {
        assertNull(UpiParser.parse("https://pay?pa=merchant%40bank"))
        assertNull(UpiParser.parse("upi://pay?pa=merchant%40bank&pa=other%40bank"))
        assertNull(UpiParser.parse("upi://pay?pa=merchant%40bank&am=0"))
        assertNull(UpiParser.parse("upi://pay?pa=merchant%40bank&am=1.234"))
        assertFalse(UpiParser.isValidVpa("merchant"))
        assertTrue(UpiParser.isValidVpa("merchant.name@bank"))
    }

    @Test fun upiBuilderRoundTripsOptionalFields() {
        val uri = UpiParser.buildUri("shop@bank", "Tea & Coffee", "25.50", "Order 7")
        assertNotNull(uri)
        val parsed = UpiParser.parse(uri!!)
        assertEquals("shop@bank", parsed?.payeeVpa)
        assertEquals("Tea & Coffee", parsed?.payeeName)
        assertEquals("25.50", parsed?.amount)
        assertEquals("Order 7", parsed?.note)
        assertEquals("INR", parsed?.currency)
    }

    @Test fun contentBuildersValidateAndFormatCommonPayloads() {
        assertEquals("https://example.com", QrContentBuilder.build(QrContentType.WEBSITE, QrFields("example.com")).content)
        assertEquals("tel:+911234567890", QrContentBuilder.build(QrContentType.PHONE, QrFields("+91 1234567890")).content)
        assertTrue(QrContentBuilder.build(QrContentType.WIFI, QrFields("Cafe", "secret", "WPA")).content!!.startsWith("WIFI:T:WPA;S:Cafe;"))
        assertTrue(QrContentBuilder.build(QrContentType.EMAIL, QrFields("not-an-email")).content == null)
        assertTrue(QrContentBuilder.build(QrContentType.WHATSAPP, QrFields("+91 98765 43210", "Hello there")).content!!.contains("wa.me/919876543210"))
        assertTrue(QrContentBuilder.build(QrContentType.MAPS, QrFields("New Delhi")).content!!.contains("maps/search"))
    }

    @Test fun svgExportIsVectorAndContainsNoUnescapedUserMarkup() {
        val svg = QrImageFactory.createSvg("<script>alert(1)</script>", 0xFF111827.toInt(), 0xFFFFFFFF.toInt())
        assertTrue(svg.startsWith("<svg"))
        assertTrue(svg.contains("<path d=\""))
        assertFalse(svg.contains("<script>"))
        assertTrue(svg.contains("shape-rendering=\"crispEdges\""))
    }
}
