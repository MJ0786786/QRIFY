package com.qrify.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.qrify.app.R
import com.qrify.app.data.Exporters
import com.qrify.app.domain.ContentResult
import com.qrify.app.domain.QrContentBuilder
import com.qrify.app.domain.QrContentType
import com.qrify.app.domain.QrFields
import com.qrify.app.domain.QrImageFactory
import com.qrify.app.domain.UpiParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val foregroundChoices = listOf(0xFF111827.toInt(), 0xFF153A35.toInt(), 0xFF243B70.toInt(), 0xFF5A254A.toInt())
private val backgroundChoices = listOf(0xFFFFFFFF.toInt(), 0xFFF4F1EA.toInt(), 0xFFEAF2F5.toInt())

@Composable
fun CreateScreen(
    initialType: QrContentType,
    onSaved: (String, String) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var type by remember(initialType) { mutableStateOf(initialType) }
    var fields by remember(type) { mutableStateOf(QrFields()) }
    var typeMenu by remember { mutableStateOf(false) }
    var size by rememberSaveable { mutableStateOf(384) }
    var correction by rememberSaveable { mutableStateOf("H") }
    var foreground by rememberSaveable { mutableStateOf(foregroundChoices.first()) }
    var background by rememberSaveable { mutableStateOf(backgroundChoices.first()) }
    var logo by remember { mutableStateOf<Bitmap?>(null) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var qrContent by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf("") }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            logo = withContext(Dispatchers.IO) { decodeSmallBitmap(context, uri) }
        }
    }
    val pngLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val snapshot = qrBitmap
        if (uri != null && snapshot != null) scope.launch {
            runCatching { withContext(Dispatchers.IO) { Exporters.writeBitmap(context, uri, snapshot, Bitmap.CompressFormat.PNG) } }
                .onSuccess { onMessage(context.getString(R.string.save_history)) }
                .onFailure { onMessage(context.getString(R.string.export_failed)) }
        }
    }
    val jpgLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/jpeg")) { uri ->
        val snapshot = qrBitmap
        if (uri != null && snapshot != null) scope.launch {
            runCatching { withContext(Dispatchers.IO) { Exporters.writeBitmap(context, uri, snapshot, Bitmap.CompressFormat.JPEG) } }
                .onSuccess { onMessage(context.getString(R.string.save_history)) }
                .onFailure { onMessage(context.getString(R.string.export_failed)) }
        }
    }
    val svgLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/svg+xml")) { uri ->
        val content = qrContent
        if (uri != null && content.isNotBlank()) scope.launch {
            runCatching {
                val svg = withContext(Dispatchers.Default) {
                    QrImageFactory.createSvg(content, foreground, background, ErrorCorrectionLevel.valueOf(correction))
                }
                withContext(Dispatchers.IO) { Exporters.writeSvg(context, uri, svg) }
            }.onSuccess { onMessage(context.getString(R.string.save_history)) }
                .onFailure { onMessage(context.getString(R.string.export_failed)) }
        }
    }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val content = qrContent
        val label = typeLabel(context, type)
        if (uri != null && content.isNotBlank()) scope.launch {
            runCatching { withContext(Dispatchers.IO) { Exporters.writePdf(context, uri, listOf(Exporters.PdfItem(label, content))) } }
                .onSuccess { onMessage(context.getString(R.string.save_history)) }
                .onFailure { onMessage(context.getString(R.string.export_failed)) }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
        Spacer(Modifier.height(18.dp))
        Text(stringResource(R.string.create), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Box {
            OutlinedCard(
                onClick = { typeMenu = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .7f))
            ) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.QrCode2, contentDescription = null)
                    Spacer(Modifier.size(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.qr_type), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(typeLabel(type), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                    }
                    Text("⌄", style = MaterialTheme.typography.titleLarge)
                }
            }
            DropdownMenu(expanded = typeMenu, onDismissRequest = { typeMenu = false }) {
                QrContentType.entries.forEach { candidate ->
                    DropdownMenuItem(
                        text = { Text(typeLabel(candidate)) },
                        onClick = { type = candidate; typeMenu = false; qrBitmap = null; qrContent = ""; errorText = "" }
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        InputFields(type, fields, onChange = { fields = it })
        if (errorText.isNotEmpty()) Text(errorText, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))

        Spacer(Modifier.height(14.dp))
        Text(stringResource(R.string.qr_size), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(256, 384, 512).forEach { value -> FilterChip(selected = size == value, onClick = { size = value }, label = { Text("${value}px") }) }
        }
        Text(stringResource(R.string.error_correction), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("L", "M", "Q", "H").forEach { value -> FilterChip(selected = correction == value, onClick = { correction = value }, label = { Text(value) }) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            ColorPicker(stringResource(R.string.foreground), foregroundChoices, foreground, onSelect = { foreground = it })
            ColorPicker(stringResource(R.string.background), backgroundChoices, background, onSelect = { background = it })
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null)
                Spacer(Modifier.size(5.dp))
                Text(stringResource(R.string.add_logo))
            }
            if (logo != null) TextButton(onClick = { logo = null }) { Text(stringResource(R.string.remove_logo)) }
        }
        if (logo != null) Text(stringResource(R.string.svg_logo_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                val result = QrContentBuilder.build(type, fields)
                if (!result.valid) {
                    errorText = when {
                        type == QrContentType.UPI && !UpiParser.isValidVpa(fields.first.trim()) -> context.getString(R.string.invalid_upi)
                        type == QrContentType.UPI && fields.third.isNotBlank() -> context.getString(R.string.invalid_amount)
                        else -> context.getString(R.string.invalid_input)
                    }
                    return@Button
                }
                errorText = ""
                val content = result.content!!
                scope.launch {
                    try {
                        val base = withContext(Dispatchers.Default) {
                            QrImageFactory.createBitmap(content, size, foreground, background, ErrorCorrectionLevel.valueOf(correction))
                        }
                        val rendered = logo?.let { QrImageFactory.overlayLogo(base, it) } ?: base
                        qrBitmap = rendered
                        qrContent = content
                        onSaved(typeLabel(context, type), content)
                    } catch (_: Exception) {
                        errorText = context.getString(R.string.invalid_input)
                    }
                }
            }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)
        ) { Text(stringResource(R.string.generate)) }

        qrBitmap?.let { bitmap ->
            Spacer(Modifier.height(18.dp))
            Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.generated_qr), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(12.dp))
                    Image(bitmap.asImageBitmap(), contentDescription = stringResource(R.string.generated_qr), modifier = Modifier.size(220.dp).clip(RoundedCornerShape(12.dp)))
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { Exporters.shareBitmap(context, bitmap) }) {
                            Icon(Icons.Outlined.Share, contentDescription = null); Spacer(Modifier.size(5.dp)); Text(stringResource(R.string.share_image))
                        }
                        OutlinedButton(onClick = { pngLauncher.launch("qrify-${System.currentTimeMillis()}.png") }) { Text(stringResource(R.string.export_png)) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { jpgLauncher.launch("qrify-${System.currentTimeMillis()}.jpg") }) { Text(stringResource(R.string.export_jpg)) }
                        TextButton(onClick = { svgLauncher.launch("qrify-${System.currentTimeMillis()}.svg") }) { Text(stringResource(R.string.export_svg)) }
                        TextButton(onClick = { pdfLauncher.launch("qrify-${System.currentTimeMillis()}.pdf") }) { Text(stringResource(R.string.export_pdf)) }
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun InputFields(type: QrContentType, fields: QrFields, onChange: (QrFields) -> Unit) {
    when (type) {
        QrContentType.WEBSITE -> Field(stringResource(R.string.field_url), fields.first) { onChange(fields.copy(first = it)) }
        QrContentType.TEXT, QrContentType.CUSTOM -> Field(stringResource(R.string.field_content), fields.first, multiline = true) { onChange(fields.copy(first = it)) }
        QrContentType.EMAIL -> {
            Field(stringResource(R.string.field_address), fields.first) { onChange(fields.copy(first = it)) }
            Field(stringResource(R.string.field_subject), fields.second) { onChange(fields.copy(second = it)) }
            Field(stringResource(R.string.field_message), fields.third, multiline = true) { onChange(fields.copy(third = it)) }
        }
        QrContentType.PHONE -> Field(stringResource(R.string.field_phone), fields.first) { onChange(fields.copy(first = it)) }
        QrContentType.SMS -> {
            Field(stringResource(R.string.field_phone), fields.first) { onChange(fields.copy(first = it)) }
            Field(stringResource(R.string.field_message), fields.second, multiline = true) { onChange(fields.copy(second = it)) }
        }
        QrContentType.WIFI -> {
            Field(stringResource(R.string.field_ssid), fields.first) { onChange(fields.copy(first = it)) }
            Field(stringResource(R.string.field_password), fields.second) { onChange(fields.copy(second = it)) }
            Field(stringResource(R.string.field_security), fields.third.ifBlank { "WPA" }) { onChange(fields.copy(third = it)) }
        }
        QrContentType.CONTACT -> {
            Field(stringResource(R.string.field_name), fields.first) { onChange(fields.copy(first = it)) }
            Field(stringResource(R.string.field_phone), fields.second) { onChange(fields.copy(second = it)) }
            Field(stringResource(R.string.field_email), fields.third) { onChange(fields.copy(third = it)) }
        }
        QrContentType.WHATSAPP -> {
            Field(stringResource(R.string.field_phone), fields.first) { onChange(fields.copy(first = it)) }
            Field(stringResource(R.string.field_message), fields.second, multiline = true) { onChange(fields.copy(second = it)) }
        }
        QrContentType.UPI -> {
            Field(stringResource(R.string.field_vpa), fields.first) { onChange(fields.copy(first = it)) }
            Field(stringResource(R.string.field_payee), fields.second) { onChange(fields.copy(second = it)) }
            Field(stringResource(R.string.field_amount), fields.third) { onChange(fields.copy(third = it)) }
            Field(stringResource(R.string.field_note), fields.fourth) { onChange(fields.copy(fourth = it)) }
        }
        QrContentType.MAPS -> Field(stringResource(R.string.field_map), fields.first) { onChange(fields.copy(first = it)) }
    }
}

@Composable
private fun Field(label: String, value: String, multiline: Boolean = false, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onValueChange, label = { Text(label) }, modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        singleLine = !multiline, minLines = if (multiline) 2 else 1, maxLines = if (multiline) 4 else 1,
        shape = RoundedCornerShape(16.dp)
    )
}

@Composable
private fun ColorPicker(label: String, colors: List<Int>, selected: Int, onSelect: (Int) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.padding(top = 6.dp)) {
            colors.forEach { color ->
                Box(
                    Modifier.size(29.dp).clip(CircleShape).background(Color(color))
                        .border(if (color == selected) 2.dp else 1.dp, if (color == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape)
                        .clickable { onSelect(color) }
                )
            }
        }
    }
}

@Composable
private fun typeLabel(type: QrContentType): String = stringResource(when (type) {
    QrContentType.WEBSITE -> R.string.type_url
    QrContentType.TEXT -> R.string.type_text
    QrContentType.EMAIL -> R.string.type_email
    QrContentType.PHONE -> R.string.type_phone
    QrContentType.SMS -> R.string.type_sms
    QrContentType.WIFI -> R.string.type_wifi
    QrContentType.CONTACT -> R.string.type_contact
    QrContentType.WHATSAPP -> R.string.type_whatsapp
    QrContentType.UPI -> R.string.type_upi
    QrContentType.MAPS -> R.string.type_maps
    QrContentType.CUSTOM -> R.string.type_custom
})

private fun typeLabel(context: Context, type: QrContentType): String = context.getString(when (type) {
    QrContentType.WEBSITE -> R.string.type_url
    QrContentType.TEXT -> R.string.type_text
    QrContentType.EMAIL -> R.string.type_email
    QrContentType.PHONE -> R.string.type_phone
    QrContentType.SMS -> R.string.type_sms
    QrContentType.WIFI -> R.string.type_wifi
    QrContentType.CONTACT -> R.string.type_contact
    QrContentType.WHATSAPP -> R.string.type_whatsapp
    QrContentType.UPI -> R.string.type_upi
    QrContentType.MAPS -> R.string.type_maps
    QrContentType.CUSTOM -> R.string.type_custom
})

private fun decodeSmallBitmap(context: Context, uri: Uri): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    val largest = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
    val sample = Integer.highestOneBit((largest / 512).coerceAtLeast(1))
    val options = BitmapFactory.Options().apply { inSampleSize = sample.coerceAtLeast(1) }
    return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
}
