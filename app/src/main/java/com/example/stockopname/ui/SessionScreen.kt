package com.example.stockopname.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.stockopname.data.Item
import com.example.stockopname.data.ScanLog
import com.example.stockopname.util.Csv
import com.example.stockopname.util.ScanFeedback
import com.example.stockopname.util.clock
import com.example.stockopname.util.fmt
import com.example.stockopname.util.shareCsv
import com.example.stockopname.util.shortTime
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionScreen(
    onBack: () -> Unit,
    onReport: (Long) -> Unit,
    vm: SessionViewModel = viewModel(factory = AppViewModels.Factory),
) {
    val context = LocalContext.current
    val session by vm.session.collectAsStateWithLifecycle()
    val rows by vm.rows.collectAsStateWithLifecycle()
    val askQty by vm.askQty.collectAsStateWithLifecycle()
    val dialog by vm.dialog.collectAsStateWithLifecycle()
    val last by vm.lastScan.collectAsStateWithLifecycle()
    val logs by vm.logs.collectAsStateWithLifecycle()
    var showLog by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val closed = session?.closed == true

    var cameraOn by rememberSaveable { mutableStateOf(true) }
    var torch by rememberSaveable { mutableStateOf(false) }
    var manual by remember { mutableStateOf("") }
    val manualFocus = remember { FocusRequester() }

    val feedback = remember { ScanFeedback(context) }
    DisposableEffect(Unit) { onDispose { feedback.release() } }
    LaunchedEffect(Unit) { vm.beep.collect { feedback.play(it) } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(session?.name.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        session?.location?.takeIf { it.isNotBlank() }?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") } },
                actions = {
                    IconButton(onClick = { showLog = true }) { Icon(Icons.Default.History, "Riwayat scan") }
                    IconButton(onClick = { vm.setClosed(!closed) }) {
                        Icon(if (closed) Icons.Default.Lock else Icons.Default.LockOpen, if (closed) "Buka sesi" else "Tutup sesi")
                    }
                    IconButton(onClick = { onReport(vm.sessionId) }) { Icon(Icons.Default.Assessment, "Laporan") }
                },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (closed) {
                Text(
                    "Sesi ditutup — scan dinonaktifkan. Tekan ikon gembok untuk membuka kembali.",
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.errorContainer).padding(12.dp),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            } else {
                if (cameraOn) {
                    CameraPermissionGate(Modifier.fillMaxWidth().height(220.dp)) {
                        BarcodeScanner(
                            modifier = Modifier.fillMaxWidth().height(220.dp),
                            torchOn = torch,
                            onBarcode = vm::onCode,
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = cameraOn, onClick = { cameraOn = !cameraOn },
                        label = { Text("Kamera") },
                        leadingIcon = { Icon(if (cameraOn) Icons.Default.Videocam else Icons.Default.VideocamOff, null) },
                    )
                    if (cameraOn) {
                        FilterChip(
                            selected = torch, onClick = { torch = !torch },
                            label = { Text("Senter") },
                            leadingIcon = { Icon(if (torch) Icons.Default.FlashOn else Icons.Default.FlashOff, null) },
                        )
                    }
                    FilterChip(
                        selected = askQty, onClick = { vm.askQty.value = !askQty },
                        label = { Text(if (askQty) "Input jumlah" else "Otomatis +1") },
                    )
                }
                // Input manual — juga untuk scanner fisik (Bluetooth/USB) yang mengetik + Enter
                OutlinedTextField(
                    value = manual,
                    onValueChange = { manual = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).focusRequester(manualFocus),
                    placeholder = { Text("Ketik barcode / pakai scanner fisik") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        vm.onCode(manual); manual = ""; manualFocus.requestFocus()
                    }),
                    trailingIcon = {
                        IconButton(onClick = { vm.onCode(manual); manual = "" }) { Icon(Icons.AutoMirrored.Filled.Send, "Proses") }
                    },
                )
                last?.let { LastScanCard(it) }
            }

            Text(
                "${rows.size} jenis barang • total ${rows.sumOf { it.counted ?: 0.0 }.fmt()} unit",
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelLarge,
            )
            HorizontalDivider()
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(rows, key = { it.barcode }) { r ->
                    Row(
                        Modifier.fillMaxWidth().clickable(enabled = !closed) { vm.editRow(r) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                r.name ?: "⚠ Tidak terdaftar",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (r.name == null) MaterialTheme.colorScheme.error else Color.Unspecified,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            Text(r.barcode, style = MaterialTheme.typography.bodySmall)
                            r.updatedAt?.let {
                                Text(
                                    "Terakhir: ${it.shortTime()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        Text(
                            "${r.counted?.fmt() ?: "0"} ${r.unit.orEmpty()}",
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                        )
                    }
                    HorizontalDivider()
                }
            }
        }
    }

    when (val d = dialog) {
        is SessionDialog.Qty -> QtyDialog(
            d,
            onDismiss = vm::dismissDialog,
            onSubmit = { vm.submitQty(d.barcode, it, d.replace, d.fromScan) },
            onDelete = { vm.remove(d.barcode) },
        )
        is SessionDialog.Unknown -> UnknownBarcodeDialog(
            barcode = d.barcode,
            onDismiss = vm::dismissDialog,
            onRegister = { item, qty -> vm.registerAndCount(item, qty) },
            onCountOnly = { vm.countUnregistered(d.barcode, 1.0) },
        )
        null -> Unit
    }

    if (showLog) {
        ScanLogDialog(
            logs = logs,
            onShare = {
                showLog = false
                scope.launch { vm.exportLogs()?.let { (name, csv) -> shareCsv(context, name, csv) } }
            },
            onDismiss = { showLog = false },
        )
    }
}

@Composable
private fun ScanLogDialog(logs: List<ScanLog>, onShare: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Riwayat scan (${logs.size})") },
        text = {
            if (logs.isEmpty()) {
                Text("Belum ada scan di sesi ini.")
            } else {
                LazyColumn(Modifier.heightIn(max = 440.dp)) {
                    items(logs, key = { it.id }) { l ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                l.time.clock(),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(end = 10.dp),
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    l.name ?: "⚠ Tidak terdaftar",
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "${l.time.shortTime()} • ${l.barcode}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    if (l.mode == "Set total") "= ${l.qty.fmt()}" else "+${l.qty.fmt()}",
                                    fontWeight = FontWeight.Bold,
                                )
                                Text("total ${l.total.fmt()}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = { TextButton(enabled = logs.isNotEmpty(), onClick = onShare) { Text("Bagikan CSV") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Tutup") } },
    )
}

@Composable
private fun LastScanCard(s: LastScan) {
    val colors = if (s.ok) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    else CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    Card(Modifier.fillMaxWidth().padding(12.dp, 8.dp, 12.dp, 0.dp), colors = colors) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(s.name ?: "Barcode tidak terdaftar", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${s.barcode} • discan ${s.time.clock()}", style = MaterialTheme.typography.bodySmall)
            }
            Text(s.total.fmt(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun QtyDialog(d: SessionDialog.Qty, onDismiss: () -> Unit, onSubmit: (Double) -> Unit, onDelete: () -> Unit) {
    var text by remember { mutableStateOf(if (d.replace) d.current.fmt() else "1") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val value = Csv.parseNumber(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(d.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${d.barcode}\nSudah terhitung: ${d.current.fmt()}")
                OutlinedTextField(
                    text, { text = it },
                    label = { Text(if (d.replace) "Jumlah fisik (total)" else "Tambah jumlah") },
                    singleLine = true,
                    modifier = Modifier.focusRequester(focus),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { value?.let(onSubmit) }),
                )
            }
        },
        confirmButton = { TextButton(enabled = value != null, onClick = { value?.let(onSubmit) }) { Text("Simpan") } },
        dismissButton = {
            Row {
                if (d.replace) TextButton(onClick = onDelete) { Text("Hapus", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text("Batal") }
            }
        },
    )
}

@Composable
private fun UnknownBarcodeDialog(
    barcode: String,
    onDismiss: () -> Unit,
    onRegister: (Item, Double) -> Unit,
    onCountOnly: () -> Unit,
) {
    var register by remember { mutableStateOf(false) }
    if (!register) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Barcode tidak dikenal") },
            text = { Text("Barcode $barcode belum ada di master barang.") },
            confirmButton = { TextButton(onClick = { register = true }) { Text("Daftarkan") } },
            dismissButton = {
                Row {
                    TextButton(onClick = onCountOnly) { Text("Hitung saja") }
                    TextButton(onClick = onDismiss) { Text("Batal") }
                }
            },
        )
    } else {
        var countText by remember { mutableStateOf("1") }
        ItemFormDialog(
            initial = Item(barcode = barcode, name = ""),
            barcodeEditable = false,
            title = "Daftarkan Barang",
            onDismiss = onDismiss,
            onSave = { onRegister(it, Csv.parseNumber(countText) ?: 1.0) },
            extraField = {
                OutlinedTextField(
                    countText, { countText = it },
                    label = { Text("Jumlah fisik dihitung") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            },
        )
    }
}

/** Meminta izin kamera bila belum diberikan. */
@Composable
fun CameraPermissionGate(modifier: Modifier, content: @Composable () -> Unit) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) launcher.launch(Manifest.permission.CAMERA) }

    if (granted) content()
    else Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Izin kamera diperlukan untuk scan barcode", color = Color.White, textAlign = TextAlign.Center)
            Button(onClick = { launcher.launch(Manifest.permission.CAMERA) }, modifier = Modifier.padding(top = 8.dp)) {
                Text("Izinkan Kamera")
            }
        }
    }
}
