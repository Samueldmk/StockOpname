package com.example.stockopname.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.stockopname.data.Item
import com.example.stockopname.data.OpnameSession
import com.example.stockopname.util.Csv
import com.example.stockopname.util.fmt
import com.example.stockopname.util.shareCsv
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(onOpenSession: (Long) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0, onClick = { tab = 0 },
                    icon = { Icon(Icons.Default.QrCodeScanner, null) }, label = { Text("Opname") },
                )
                NavigationBarItem(
                    selected = tab == 1, onClick = { tab = 1 },
                    icon = { Icon(Icons.Default.Inventory2, null) }, label = { Text("Master Barang") },
                )
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad)) {
            if (tab == 0) SessionsTab(onOpenSession) else ItemsTab()
        }
    }
}

// ============================================================ Tab sesi opname
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SessionsTab(onOpenSession: (Long) -> Unit, vm: SessionsViewModel = viewModel(factory = AppViewModels.Factory)) {
    val sessions by vm.sessions.collectAsStateWithLifecycle()
    var showNew by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<OpnameSession?>(null) }
    val df = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Sesi Stock Opname") }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showNew = true },
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text("Sesi Baru") },
            )
        },
    ) { pad ->
        if (sessions.isEmpty()) {
            EmptyState(Modifier.padding(pad), "Belum ada sesi opname.\nTekan \"Sesi Baru\" untuk mulai menghitung stok.")
        }
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 88.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(sessions, key = { it.session.id }) { s ->
                Card(Modifier.fillMaxWidth().clickable { onOpenSession(s.session.id) }) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(s.session.name, style = MaterialTheme.typography.titleMedium)
                                if (s.session.closed) {
                                    Icon(Icons.Default.Lock, "Ditutup", Modifier.padding(start = 6.dp).padding(top = 2.dp))
                                }
                            }
                            if (s.session.location.isNotBlank()) Text("📍 ${s.session.location}", style = MaterialTheme.typography.bodyMedium)
                            Text(df.format(Date(s.session.createdAt)), style = MaterialTheme.typography.bodySmall)
                            Text(
                                "${s.itemCount} jenis barang • total ${s.totalQty.fmt()} unit",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(onClick = { toDelete = s.session }) { Icon(Icons.Default.Delete, "Hapus") }
                    }
                }
            }
        }
    }

    if (showNew) {
        var name by remember { mutableStateOf("Opname " + SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date())) }
        var loc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNew = false },
            title = { Text("Sesi Opname Baru") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Nama sesi") }, singleLine = true)
                    OutlinedTextField(loc, { loc = it }, label = { Text("Lokasi / Gudang / Rak") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    showNew = false
                    vm.create(name, loc, onOpenSession)
                }) { Text("Mulai") }
            },
            dismissButton = { TextButton(onClick = { showNew = false }) { Text("Batal") } },
        )
    }

    toDelete?.let { s ->
        ConfirmDialog(
            title = "Hapus sesi?",
            message = "Sesi \"${s.name}\" beserta seluruh hasil hitungnya akan dihapus permanen.",
            onConfirm = { vm.delete(s); toDelete = null },
            onDismiss = { toDelete = null },
        )
    }
}

// ============================================================ Tab master barang
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ItemsTab(vm: ItemsViewModel = viewModel(factory = AppViewModels.Factory)) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val items by vm.items.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Item?>(null) }
    var isNew by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<Item?>(null) }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { vm.importCsv(context.contentResolver, it) }
    }
    LaunchedEffect(Unit) {
        vm.messages.collect { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Master Barang") },
                actions = {
                    IconButton(onClick = {
                        importer.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel", "*/*"))
                    }) { Icon(Icons.Default.FileUpload, "Impor CSV") }
                    IconButton(onClick = {
                        scope.launch { shareCsv(context, "master_barang.csv", vm.exportCsv()) }
                    }) { Icon(Icons.Default.FileDownload, "Ekspor CSV") }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { isNew = true; editing = Item(barcode = "", name = "") },
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text("Barang") },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad)) {
            OutlinedTextField(
                value = query,
                onValueChange = { vm.query.value = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                placeholder = { Text("Cari nama / barcode") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                singleLine = true,
            )
            if (items.isEmpty() && query.isBlank()) {
                EmptyState(
                    Modifier,
                    "Belum ada data barang.\n\nTambah manual dengan tombol \"+ Barang\", atau impor CSV " +
                        "(ikon unggah) dengan kolom:\nbarcode ; nama ; satuan ; stok_sistem",
                )
            }
            LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 88.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(items, key = { it.barcode }) { item ->
                    Card(Modifier.fillMaxWidth().clickable { isNew = false; editing = item }) {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(item.barcode, style = MaterialTheme.typography.bodySmall)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(item.systemQty.fmt(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(item.unit, style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { toDelete = item }) { Icon(Icons.Default.Delete, "Hapus") }
                        }
                    }
                }
            }
        }
    }

    editing?.let { item ->
        ItemFormDialog(
            initial = item,
            barcodeEditable = isNew,
            title = if (isNew) "Tambah Barang" else "Ubah Barang",
            onDismiss = { editing = null },
            onSave = { vm.save(it); editing = null },
        )
    }
    toDelete?.let { item ->
        ConfirmDialog(
            title = "Hapus barang?",
            message = "${item.name} (${item.barcode}) akan dihapus dari master barang.",
            onConfirm = { vm.delete(item); toDelete = null },
            onDismiss = { toDelete = null },
        )
    }
}

// ============================================================ Komponen bersama
@Composable
fun ItemFormDialog(
    initial: Item,
    barcodeEditable: Boolean,
    title: String,
    onDismiss: () -> Unit,
    onSave: (Item) -> Unit,
    extraField: (@Composable () -> Unit)? = null,
) {
    var barcode by remember { mutableStateOf(initial.barcode) }
    var name by remember { mutableStateOf(initial.name) }
    var unit by remember { mutableStateOf(initial.unit) }
    var qty by remember { mutableStateOf(if (initial.barcode.isEmpty()) "" else initial.systemQty.fmt()) }
    var scanning by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    barcode, { barcode = it.trim() },
                    label = { Text("Barcode") }, singleLine = true, enabled = barcodeEditable,
                    trailingIcon = {
                        if (barcodeEditable) IconButton(onClick = { scanning = true }) { Icon(Icons.Default.QrCodeScanner, "Scan") }
                    },
                )
                OutlinedTextField(name, { name = it }, label = { Text("Nama barang") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(unit, { unit = it }, label = { Text("Satuan") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(
                        qty, { qty = it }, label = { Text("Stok sistem") }, singleLine = true,
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                }
                extraField?.invoke()
            }
        },
        confirmButton = {
            TextButton(
                enabled = barcode.isNotBlank() && name.isNotBlank(),
                onClick = {
                    onSave(Item(barcode.trim(), name.trim(), unit.trim().ifEmpty { "PCS" }, Csv.parseNumber(qty) ?: 0.0))
                },
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )

    if (scanning) {
        ScanOnceDialog(onDismiss = { scanning = false }, onResult = { barcode = it; scanning = false })
    }
}

/** Dialog layar penuh: scan satu barcode lalu tutup. */
@Composable
fun ScanOnceDialog(onDismiss: () -> Unit, onResult: (String) -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        CameraPermissionGate(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize()) {
                BarcodeScanner(Modifier.fillMaxSize(), onBarcode = onResult)
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.BottomCenter).padding(32.dp)) {
                    Text("Tutup", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.inversePrimary)
                }
            }
        }
    }
}

@Composable
fun ConfirmDialog(title: String, message: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Ya") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

@Composable
fun EmptyState(modifier: Modifier, text: String) {
    Box(modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
