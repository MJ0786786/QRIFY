package com.qrify.app.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.qrify.app.R

@Composable
fun ScanScreen(onScan: (String, String) -> Unit) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var hasPermission by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var scanActive by remember { mutableStateOf(true) }
    var continuous by remember { mutableStateOf(false) }
    var torchEnabled by remember { mutableStateOf(false) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var cameraUnavailable by remember { mutableStateOf(false) }
    var lastGalleryError by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
    }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scanGalleryImage(context, uri, onResult = { raw, format ->
            lastGalleryError = false
            scanActive = continuous
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onScan(raw, barcodeFormatName(format))
        }, onNoResult = { lastGalleryError = true })
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.scan), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.align_code), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilterChip(selected = continuous, onClick = { continuous = !continuous }, label = { Text(stringResource(R.string.continuous_scan)) })
        }
        Spacer(Modifier.height(14.dp))
        Card(
            modifier = Modifier.fillMaxWidth().weight(1f),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF111318))
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (hasPermission) {
                    CameraPreview(
                        enabled = scanActive,
                        onBarcode = { raw, format ->
                            if (scanActive) {
                                if (!continuous) scanActive = false
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onScan(raw, barcodeFormatName(format))
                            }
                        },
                        onCamera = { camera = it; cameraUnavailable = it == null },
                        modifier = Modifier.fillMaxSize()
                    )
                    val scanTransition = rememberInfiniteTransition(label = "scan-line")
                    val scanLineY by scanTransition.animateFloat(
                        initialValue = 4f, targetValue = 230f,
                        animationSpec = infiniteRepeatable(tween(1_800), repeatMode = RepeatMode.Reverse),
                        label = "scan-line-offset"
                    )
                    Box(Modifier.fillMaxWidth(.70f).height(250.dp)) {
                        Box(Modifier.fillMaxSize().border(BorderStroke(2.dp, Color.White.copy(alpha = .9f)), RoundedCornerShape(24.dp)))
                        Box(Modifier.fillMaxWidth().padding(horizontal = 7.dp).offset(y = scanLineY.dp).height(2.dp).background(Color(0xFFBDEFE2)).clip(RoundedCornerShape(2.dp)))
                    }
                    if (cameraUnavailable) {
                        Surface(color = Color.Black.copy(alpha = .72f), shape = RoundedCornerShape(18.dp), modifier = Modifier.padding(16.dp)) {
                            Text(stringResource(R.string.no_camera), color = Color.White, modifier = Modifier.padding(16.dp))
                        }
                    }
                    if (!scanActive) {
                        Surface(color = Color.Black.copy(alpha = .60f), shape = RoundedCornerShape(50)) {
                            Text(stringResource(R.string.scan_result), color = Color.White, modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp))
                        }
                    }
                } else {
                    Column(Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, tint = Color.White, modifier = Modifier.size(42.dp))
                        Text(stringResource(R.string.camera_permission_title), style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.camera_permission_body), style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = .78f))
                        Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) { Text(stringResource(R.string.enable_camera)) }
                    }
                }
            }
        }
        if (!hasPermission) {
            Text(stringResource(R.string.permission_denied), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
        }
        if (lastGalleryError) {
            Text(stringResource(R.string.scan_failed), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    scanActive = true
                    torchEnabled = false
                    galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }, modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Outlined.ImageSearch, contentDescription = null)
                Spacer(Modifier.size(7.dp))
                Text(stringResource(R.string.choose_image))
            }
            OutlinedButton(
                enabled = hasPermission && camera?.cameraInfo?.hasFlashUnit() == true,
                onClick = {
                    val next = !torchEnabled
                    camera?.cameraControl?.enableTorch(next)
                    torchEnabled = next
                }
            ) {
                Icon(if (torchEnabled) Icons.Outlined.FlashOn else Icons.Outlined.FlashOff, contentDescription = stringResource(R.string.torch))
            }
        }
        if (hasPermission && !scanActive) {
            Button(onClick = { scanActive = true }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Text(stringResource(R.string.scan_again))
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

private fun scanGalleryImage(
    context: Context,
    uri: Uri,
    onResult: (String, Int) -> Unit,
    onNoResult: () -> Unit
) {
    try {
        val image = InputImage.fromFilePath(context, uri)
        val options = BarcodeScannerOptions.Builder().setBarcodeFormats(
            Barcode.FORMAT_QR_CODE,
            Barcode.FORMAT_EAN_8, Barcode.FORMAT_EAN_13, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E,
            Barcode.FORMAT_CODE_39, Barcode.FORMAT_CODE_93, Barcode.FORMAT_CODE_128,
            Barcode.FORMAT_ITF, Barcode.FORMAT_CODABAR, Barcode.FORMAT_PDF417,
            Barcode.FORMAT_AZTEC, Barcode.FORMAT_DATA_MATRIX
        ).build()
        val scanner = BarcodeScanning.getClient(options)
        scanner.process(image)
            .addOnSuccessListener { barcodes ->
                val barcode = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }
                if (barcode != null) onResult(barcode.rawValue!!, barcode.format) else onNoResult()
            }
            .addOnFailureListener { onNoResult() }
            .addOnCompleteListener { scanner.close() }
    } catch (_: Exception) {
        onNoResult()
    }
}
