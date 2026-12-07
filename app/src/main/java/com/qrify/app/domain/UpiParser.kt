package com.qrify.app.domain

import java.math.BigDecimal
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

private val vpaPattern = Regex("^[A-Za-z0-9._-]{2,256}@[A-Za-z0-9.-]{2,64}$")
private val controlChars = Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F\\u007F]")

data class UpiPayment(
    val uri: String,
    val payeeVpa: String,
    val payeeName: String?,
    val amount: String?,
    val currency: String?,
    val note: String?,
    val parameters: Map<String, String>
)

object UpiParser {
    fun isValidVpa(vpa: String): Boolean = vpa.trim().matches(vpaPattern)

    fun parse(raw: String): UpiPayment? {
        if (raw.length > 2_000 || raw.any { it.isISOControl() && it != '\n' && it != '\r' && it != '\t' }) return null
        val uri = try { URI(raw.trim()) } catch (_: Exception) { return null }
        if (!uri.scheme.equals("upi", ignoreCase = true) || !uri.host.equals("pay", ignoreCase = true)) return null
        if (uri.userInfo != null || uri.fragment != null || uri.port != -1) return null
        val params = linkedMapOf<String, String>()
        val query = uri.rawQuery ?: return null
        for (entry in query.split('&')) {
            if (entry.isBlank()) continue
            val pair = entry.split('=', limit = 2)
            val key = decode(pair[0]).lowercase()
            val value = decode(pair.getOrElse(1) { "" })
            if (key.isBlank() || key.length > 64 || value.length > 512 || key in params) return null
            if (value.any { it.isISOControl() }) return null
            params[key] = value
        }
        val vpa = params["pa"]?.trim().orEmpty()
        if (!isValidVpa(vpa)) return null
        val amount = params["am"]?.trim()?.takeIf { it.isNotEmpty() }
        if (amount != null) {
            val parsed = amount.toBigDecimalOrNull() ?: return null
            if (parsed <= BigDecimal.ZERO || parsed.scale().coerceAtLeast(0) > 2 || parsed.precision() > 12) return null
        }
        val currency = params["cu"]?.trim()?.takeIf { it.isNotEmpty() }
        if (currency != null && !currency.matches(Regex("^[A-Z]{3}$"))) return null
        return UpiPayment(
            uri = raw.trim(), payeeVpa = vpa,
            payeeName = params["pn"]?.trim()?.takeIf { it.isNotEmpty() },
            amount = amount, currency = currency,
            note = params["tn"]?.trim()?.takeIf { it.isNotEmpty() },
            parameters = params.toMap()
        )
    }

    fun buildUri(vpa: String, name: String, amount: String, note: String): String? {
        val normalizedVpa = vpa.trim()
        if (!isValidVpa(normalizedVpa)) return null
        val normalizedAmount = amount.trim().takeIf { it.isNotEmpty() }
        if (normalizedAmount != null) {
            val decimal = normalizedAmount.toBigDecimalOrNull() ?: return null
            if (decimal <= BigDecimal.ZERO || decimal.scale().coerceAtLeast(0) > 2 || decimal.precision() > 12) return null
        }
        if (name.length > 80 || note.length > 120 || name.contains(controlChars) || note.contains(controlChars)) return null
        val params = mutableListOf("pa=${encode(normalizedVpa)}")
        name.trim().takeIf { it.isNotEmpty() }?.let { params += "pn=${encode(it)}" }
        normalizedAmount?.let { params += "am=${encode(it)}" }
        params += "cu=INR"
        note.trim().takeIf { it.isNotEmpty() }?.let { params += "tn=${encode(it)}" }
        params += "tr=${encode("QRIFY-${System.currentTimeMillis()}")}"
        return "upi://pay?${params.joinToString("&")}"
    }

    private fun decode(value: String): String = try {
        URLDecoder.decode(value.replace("+", "%2B"), StandardCharsets.UTF_8.name())
    } catch (_: Exception) { "" }

    private fun encode(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8.name())
        .replace("+", "%20")
}
