package com.qrify.app.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.qrify.app.R
import com.qrify.app.data.Exporters
import com.qrify.app.data.QrRecord
import com.qrify.app.data.QrifyViewModel
import com.qrify.app.domain.QrContentType
import com.qrify.app.domain.UpiParser
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

private data class ResultItem(val content: String, val format: String, val kind: String)

@Composable
fun QrifyApp(viewModel: QrifyViewModel) {
    val context = LocalContext.current
    val records by viewModel.records.collectAsStateWithLifecycle()
    val favourites by viewModel.favourites.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var result by remember { mutableStateOf<ResultItem?>(null) }
    var createType by rememberSaveable { mutableStateOf(QrContentType.WEBSITE.name) }
    var lastContent by remember { mutableStateOf("") }
    var lastTime by remember { mutableStateOf(0L) }
    var exportRecords by remember { mutableStateOf(emptyList<QrRecord>()) }
    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch {
            runCatching { withContext(Dispatchers.IO) { Exporters.writeHistoryCsv(context, uri, exportRecords) } }
                .onFailure { snackbar.showSnackbar(context.getString(R.string.export_failed)) }
        }
    }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    Exporters.writePdf(context, uri, exportRecords.map { Exporters.PdfItem(it.title, it.content) })
                }
            }.onFailure { snackbar.showSnackbar(context.getString(R.string.export_failed)) }
        }
    }

    LaunchedEffect(prefs.language) {
        val locales = LocaleListCompat.forLanguageTags(prefs.language)
        if (AppCompatDelegate.getApplicationLocales().toLanguageTags() != prefs.language) {
            AppCompatDelegate.setApplicationLocales(locales)
        }
    }

    fun onScanned(content: String, format: String) {
        if (content.isBlank()) return
        val now = System.currentTimeMillis()
        if (content == lastContent && now - lastTime < 2_000L) return
        lastContent = content
        lastTime = now
        val payment = UpiParser.parse(content)
        val kind = when {
            payment != null -> "upi"
            format == "QR" -> "scan"
            else -> "barcode"
        }
        viewModel.save(
            title = payment?.payeeName ?: content.take(48).ifBlank { format },
            content = content,
            kind = kind,
            format = format
        )
        result = ResultItem(content, format, kind)
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = { QrifyBottomBar(navController) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.padding(padding)
        ) {
            composable("home") {
                HomeScreen(
                    records = records,
                    favourites = favourites,
                    onScan = { navController.navigate("scan") },
                    onCreate = { createType = QrContentType.WEBSITE.name; navController.navigate("create") },
                    onCreateUpi = { createType = QrContentType.UPI.name; navController.navigate("create") },
                    onBarcode = { navController.navigate("scan") },
                    onHistory = { navController.navigate("history") },
                    onSettings = { navController.navigate("settings") },
                    onRecord = { result = ResultItem(it.content, it.format, it.kind) }
                )
            }
            composable("scan") { ScanScreen(onScan = ::onScanned) }
            composable("create") {
                CreateScreen(
                    initialType = runCatching { QrContentType.valueOf(createType) }.getOrDefault(QrContentType.WEBSITE),
                    onSaved = { type, content ->
                        viewModel.save(type, content, "generated", "QR")
                        scope.launch { snackbar.showSnackbar(context.getString(R.string.save_history)) }
                    },
                    onMessage = { text -> scope.launch { snackbar.showSnackbar(text) } }
                )
            }
            composable("history") {
                HistoryScreen(
                    records = records,
                    onOpen = { result = ResultItem(it.content, it.format, it.kind) },
                    onFavourite = { viewModel.toggleFavourite(it) },
                    onDelete = { viewModel.delete(it) },
                    onClear = { viewModel.clearHistory() },
                    onExportCsv = { list -> exportRecords = list; csvLauncher.launch("qrify-history.csv") },
                    onExportPdf = { list -> exportRecords = list; pdfLauncher.launch("qrify-codes.pdf") }
                )
            }
            composable("settings") { SettingsScreen(viewModel, records.size) }
        }
    }

    result?.let { item ->
        ScanResultDialog(
            item = item,
            onDismiss = { result = null },
            onCopied = { scope.launch { snackbar.showSnackbar(context.getString(R.string.copied)) } }
        )
    }
}

@Composable
private fun QrifyBottomBar(navController: NavHostController) {
    val navEntry by navController.currentBackStackEntryAsState()
    val current = navEntry?.destination?.route ?: "home"
    val tabs = listOf(
        Triple("home", R.string.home, Icons.Outlined.Home),
        Triple("scan", R.string.scan, Icons.Outlined.QrCodeScanner),
        Triple("create", R.string.create, Icons.Outlined.AddCircleOutline),
        Triple("history", R.string.history, Icons.Outlined.History),
        Triple("settings", R.string.settings, Icons.Outlined.Settings)
    )
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        tabs.forEach { (route, label, icon) ->
            NavigationBarItem(
                selected = current == route,
                onClick = {
                    navController.navigate(route) {
                        popUpTo("home") { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(icon, contentDescription = stringResource(label)) },
                label = { Text(stringResource(label), maxLines = 1) }
            )
        }
    }
}

@Composable
private fun HomeScreen(
    records: List<QrRecord>, favourites: List<QrRecord>, onScan: () -> Unit,
    onCreate: () -> Unit, onCreateUpi: () -> Unit, onBarcode: () -> Unit,
    onHistory: () -> Unit, onSettings: () -> Unit, onRecord: (QrRecord) -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(22.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primary) {
                Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.padding(10.dp).size(24.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("QRIFY", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.tagline), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onSettings) { Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.settings)) }
        }
        Spacer(Modifier.height(26.dp))
        Text(stringResource(R.string.hello), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(16.dp))
        Card(
            onClick = onScan,
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(Modifier.fillMaxWidth().padding(22.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.scan_now), color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(5.dp))
                    Text(stringResource(R.string.align_code), color = MaterialTheme.colorScheme.onPrimary.copy(alpha = .78f), style = MaterialTheme.typography.bodyMedium)
                }
                Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(42.dp))
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.quick_actions), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            QuickAction(Modifier.weight(1f), Icons.Outlined.AddCircleOutline, stringResource(R.string.create_qr), onCreate)
            QuickAction(Modifier.weight(1f), Icons.Outlined.Tune, stringResource(R.string.upi_tools), onCreateUpi)
            QuickAction(Modifier.weight(1f), Icons.Outlined.ImageSearch, stringResource(R.string.barcode_scan), onBarcode)
        }
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.recent_scans), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            TextButton(onClick = onHistory) { Text(stringResource(R.string.see_all)) }
        }
        if (records.isEmpty()) {
            Text(stringResource(R.string.empty_recent), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 12.dp))
        } else {
            records.take(4).forEach { RecordRow(it, onClick = { onRecord(it) }, onFavourite = {}, onDelete = {}, compact = true) }
        }
        Spacer(Modifier.height(18.dp))
        Text(stringResource(R.string.favourites), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (favourites.isEmpty()) {
            Text(stringResource(R.string.no_favourites), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 12.dp))
        } else {
            favourites.take(3).forEach { RecordRow(it, onClick = { onRecord(it) }, onFavourite = {}, onDelete = {}, compact = true) }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun QuickAction(modifier: Modifier, icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, onClick: () -> Unit) {
    OutlinedCard(
        onClick = onClick,
        modifier = modifier.height(92.dp),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .7f))
    ) {
        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(23.dp))
            Text(title, style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun HistoryScreen(
    records: List<QrRecord>, onOpen: (QrRecord) -> Unit, onFavourite: (QrRecord) -> Unit,
    onDelete: (Long) -> Unit, onClear: () -> Unit, onExportCsv: (List<QrRecord>) -> Unit,
    onExportPdf: (List<QrRecord>) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("all") }
    var confirmDelete by remember { mutableStateOf(false) }
    val filtered = remember(records, query, filter) {
        records.filter { record ->
            val matchesText = query.isBlank() || record.title.contains(query, true) || record.content.contains(query, true) || record.format.contains(query, true)
            val matchesFilter = when (filter) {
                "scans" -> record.kind in setOf("scan", "barcode", "upi")
                "generated" -> record.kind == "generated"
                else -> true
            }
            matchesText && matchesFilter
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Spacer(Modifier.height(18.dp))
        Text(stringResource(R.string.history), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.search_history)) },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            singleLine = true, shape = RoundedCornerShape(18.dp)
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("all" to R.string.all, "scans" to R.string.scans, "generated" to R.string.generated).forEach { (key, label) ->
                FilterChip(selected = filter == key, onClick = { filter = key }, label = { Text(stringResource(label)) })
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.saved_items, filtered.size), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            TextButton(enabled = filtered.isNotEmpty(), onClick = { onExportCsv(filtered) }) { Text("CSV") }
            TextButton(enabled = filtered.isNotEmpty(), onClick = { onExportPdf(filtered) }) { Text("PDF") }
            IconButton(enabled = records.isNotEmpty(), onClick = { confirmDelete = true }) { Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.delete_all)) }
        }
        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(stringResource(R.string.empty_history), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(filtered, key = { it.id }) { record ->
                    RecordRow(record, onClick = { onOpen(record) }, onFavourite = { onFavourite(record) }, onDelete = { onDelete(record.id) })
                }
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_all)) },
            text = { Text(stringResource(R.string.delete_confirm)) },
            confirmButton = { TextButton(onClick = { onClear(); confirmDelete = false }) { Text(stringResource(R.string.confirm)) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
private fun RecordRow(
    record: QrRecord, onClick: () -> Unit, onFavourite: () -> Unit, onDelete: () -> Unit,
    compact: Boolean = false
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = if (compact) 8.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
            Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, modifier = Modifier.padding(10.dp).size(19.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(record.title.ifBlank { record.format }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(record.content.replace('\n', ' '), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!compact) Text("${record.format} · ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(record.createdAt))}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!compact) {
            IconButton(onClick = onFavourite) { Icon(if (record.favourite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder, contentDescription = stringResource(R.string.favourites), tint = if (record.favourite) Color(0xFFCA3E52) else MaterialTheme.colorScheme.onSurfaceVariant) }
            IconButton(onClick = onDelete) { Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.delete)) }
        } else if (record.favourite) {
            Icon(Icons.Outlined.Favorite, contentDescription = stringResource(R.string.favourites), tint = Color(0xFFCA3E52), modifier = Modifier.padding(start = 8.dp).size(17.dp))
        }
    }
}

@Composable
private fun SettingsScreen(viewModel: QrifyViewModel, recordCount: Int) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    var clearDialog by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(22.dp))
        Text(stringResource(R.string.settings), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(22.dp))
        Text(stringResource(R.string.appearance), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("system" to R.string.theme_system, "light" to R.string.theme_light, "dark" to R.string.theme_dark).forEach { (key, label) ->
                FilterChip(selected = prefs.theme == key, onClick = { viewModel.setTheme(key) }, label = { Text(stringResource(label)) })
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.language), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("en" to R.string.english, "hi" to R.string.hindi, "pa" to R.string.punjabi).forEach { (key, label) ->
                FilterChip(selected = prefs.language == key, onClick = { viewModel.setLanguage(key) }, label = { Text(stringResource(label)) })
            }
        }
        Spacer(Modifier.height(22.dp))
        Text(stringResource(R.string.privacy), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        OutlinedCard(shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .7f))) {
            Column(Modifier.padding(16.dp)) {
                Text(stringResource(R.string.offline_private), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.camera_only_permission), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(18.dp))
        OutlinedButton(enabled = recordCount > 0, onClick = { clearDialog = true }) {
            Icon(Icons.Outlined.DeleteOutline, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.delete_all))
        }
        Spacer(Modifier.height(18.dp))
        Text(stringResource(R.string.version), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
    }
    if (clearDialog) {
        AlertDialog(
            onDismissRequest = { clearDialog = false }, title = { Text(stringResource(R.string.delete_all)) },
            text = { Text(stringResource(R.string.delete_confirm)) },
            confirmButton = { TextButton(onClick = { viewModel.clearHistory(); clearDialog = false }) { Text(stringResource(R.string.confirm)) } },
            dismissButton = { TextButton(onClick = { clearDialog = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
private fun ScanResultDialog(item: ResultItem, onDismiss: () -> Unit, onCopied: () -> Unit) {
    val context = LocalContext.current
    val upi = remember(item.content) { UpiParser.parse(item.content) }
    val url = remember(item.content) { safeHttpUrl(item.content) }
    var confirmUrl by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (upi != null) stringResource(R.string.payment_review) else stringResource(R.string.scan_result)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${item.format} · ${item.kind}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (upi != null) {
                    ResultField(stringResource(R.string.payee), upi.payeeName ?: "—")
                    ResultField(stringResource(R.string.upi_id), upi.payeeVpa)
                    upi.amount?.let { ResultField(stringResource(R.string.amount), "${it} ${upi.currency ?: "INR"}") }
                    upi.note?.let { ResultField(stringResource(R.string.note), it) }
                    Text(stringResource(R.string.payment_disclaimer), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                } else {
                    Text(item.content, style = MaterialTheme.typography.bodyMedium, maxLines = 10, overflow = TextOverflow.Ellipsis)
                    if (url != null) Text(stringResource(R.string.suspicious_link), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            if (upi != null) {
                Button(onClick = {
                    try {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(upi.uri))
                        context.startActivity(Intent.createChooser(intent, "Choose UPI app"))
                        onDismiss()
                    } catch (_: ActivityNotFoundException) {
                        Toast.makeText(context, context.getString(R.string.no_upi_app), Toast.LENGTH_LONG).show()
                    } catch (_: Exception) {
                        Toast.makeText(context, context.getString(R.string.no_upi_app), Toast.LENGTH_LONG).show()
                    }
                }) { Text(stringResource(R.string.continue_upi)) }
            } else if (url != null) {
                TextButton(onClick = { confirmUrl = true }) { Text(stringResource(R.string.open_link)) }
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = {
                    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    manager.setPrimaryClip(ClipData.newPlainText("QRIFY result", item.content))
                    Toast.makeText(context, context.getString(R.string.copied), Toast.LENGTH_SHORT).show()
                    onCopied()
                }) { Icon(Icons.Outlined.ContentCopy, contentDescription = stringResource(R.string.copy)); Spacer(Modifier.width(5.dp)); Text(stringResource(R.string.copy)) }
                TextButton(onClick = { Exporters.shareText(context, item.content) }) { Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.share)); Spacer(Modifier.width(5.dp)); Text(stringResource(R.string.share)) }
            }
        }
    )
    if (confirmUrl && url != null) {
        AlertDialog(
            onDismissRequest = { confirmUrl = false },
            title = { Text(stringResource(R.string.open_link)) },
            text = { Column { Text(url.toString()); Spacer(Modifier.height(8.dp)); Text(stringResource(R.string.suspicious_link), color = MaterialTheme.colorScheme.error) } },
            confirmButton = { TextButton(onClick = {
                confirmUrl = false
                try { context.startActivity(Intent(Intent.ACTION_VIEW, url)) }
                catch (_: Exception) { Toast.makeText(context, context.getString(R.string.export_failed), Toast.LENGTH_LONG).show() }
            }) { Text(stringResource(R.string.open)) } },
            dismissButton = { TextButton(onClick = { confirmUrl = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
private fun ResultField(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

private fun safeHttpUrl(raw: String): Uri? {
    if (raw.length > 2_000) return null
    return try {
        val uri = Uri.parse(raw.trim())
        if (uri.scheme in listOf("http", "https") && !uri.host.isNullOrBlank() && uri.userInfo == null) uri else null
    } catch (_: Exception) { null }
}
