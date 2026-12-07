package com.qrify.app.domain

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

@Suppress("EnumEntryName")
enum class QrContentType { WEBSITE, TEXT, EMAIL, PHONE, SMS, WIFI, CONTACT, WHATSAPP, UPI, MAPS, CUSTOM }

data class QrFields(
    val first: String = "",
    val second: String = "",
    val third: String = "",
    val fourth: String = ""
)

data class ContentResult(val content: String?, val error: String? = null) {
    val valid: Boolean get() = content != null
}

object QrContentBuilder {
    fun build(type: QrContentType, f: QrFields): ContentResult {
        fun fail() = ContentResult(null, "Please check the entered information.")
        fun esc(value: String) = value.replace("\\", "\\\\").replace("\r", "").replace("\n", "\\n").replace(";", "\\;").replace(",", "\\,").replace(":", "\\:")
        val one = f.first.trim()
        if (one.isBlank()) return fail()
        if (one.length > 2_000 || listOf(f.second, f.third, f.fourth).any { it.length > 2_000 }) return fail()
        val result = when (type) {
            QrContentType.WEBSITE -> {
                val url = if (one.startsWith("https://", true) || one.startsWith("http://", true)) one else "https://$one"
                val parsed = try { java.net.URI(url) } catch (_: Exception) { null }
                if (parsed == null || parsed.host.isNullOrBlank() || parsed.scheme !in listOf("http", "https") || parsed.rawUserInfo != null) return fail()
                url
            }
            QrContentType.TEXT, QrContentType.CUSTOM -> one
            QrContentType.EMAIL -> {
                if (!one.matches(Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$"))) return fail()
                buildString {
                    append("mailto:").append(one)
                    val query = mutableListOf<String>()
                    f.second.trim().takeIf { it.isNotEmpty() }?.let { query += "subject=${query(it)}" }
                    f.third.trim().takeIf { it.isNotEmpty() }?.let { query += "body=${query(it)}" }
                    if (query.isNotEmpty()) append('?').append(query.joinToString("&"))
                }
            }
            QrContentType.PHONE -> {
                val phone = one.filter { it.isDigit() || it == '+' }
                if (phone.count { it.isDigit() } < 5) return fail()
                "tel:$phone"
            }
            QrContentType.SMS -> {
                val phone = one.filter { it.isDigit() || it == '+' }
                if (phone.count { it.isDigit() } < 5) return fail()
                "smsto:$phone:${f.second}"
            }
            QrContentType.WIFI -> {
                val security = f.third.trim().ifBlank { "WPA" }.uppercase()
                if (security !in setOf("WPA", "WEP", "NOPASS") || (security != "NOPASS" && f.second.isBlank())) return fail()
                "WIFI:T:$security;S:${esc(one)};P:${esc(f.second)};H:${f.fourth.equals("true", true)};;"
            }
            QrContentType.CONTACT -> {
                val email = f.third.trim()
                if (email.isNotEmpty() && !email.matches(Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$"))) return fail()
                "BEGIN:VCARD\nVERSION:3.0\nFN:${esc(one)}\nTEL:${esc(f.second.trim())}\n" +
                    (if (email.isNotEmpty()) "EMAIL:${esc(email)}\n" else "") + "END:VCARD"
            }
            QrContentType.WHATSAPP -> {
                val phone = one.filter { it.isDigit() }
                if (phone.length < 7) return fail()
                "https://wa.me/$phone" + f.second.trim().takeIf { it.isNotEmpty() }?.let { "?text=${query(it)}" }.orEmpty()
            }
            QrContentType.UPI -> UpiParser.buildUri(one, f.second, f.third, f.fourth) ?: return ContentResult(null, "Invalid UPI ID or amount.")
            QrContentType.MAPS -> {
                if (one.startsWith("https://", true) || one.startsWith("http://", true)) {
                    val uri = try { java.net.URI(one) } catch (_: Exception) { null }
                    if (uri?.host.isNullOrBlank()) return fail()
                    one
                } else "https://www.google.com/maps/search/?api=1&query=${query(one)}"
            }
        }
        return if (result.length <= 3_000) ContentResult(result) else fail()
    }

    private fun query(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")
}
