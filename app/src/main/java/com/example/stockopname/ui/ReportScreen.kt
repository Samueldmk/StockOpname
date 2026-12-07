package com.example.stockopname.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.stockopname.data.ReportRow
import com.example.stockopname.data.RowStatus
import com.example.stockopname.util.fmt
import com.example.stockopname.util.shareCsv
import kotlinx.coroutines.launch

private val Green = Color(0xFF2E7D32)
private val Orange = Color(0xFFEF6C00)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportScreen(onBack: () -> Unit, vm: ReportViewModel = viewModel(factory = AppViewModels.Factory)) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val session by vm.session.collectAsStateWithLifecycle()
    val summary by vm.summary.collectAsStateWithLifecycle()
    val rows by vm.rows.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Laporan: ${session?.name.orEmpty()}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") } },
                actions = {
                    IconButton(onClick = {
                        scope.launch { vm.exportCsv()?.let { (name, csv) -> shareCsv(context, name, csv) } }
                    }) { Icon(Icons.Default.Share, "Ekspor CSV") }
                },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCard("Sesuai", summary.match, Green, Modifier.weight(1f))
                StatCard("Selisih", summary.diff, MaterialTheme.colorScheme.error, Modifier.weight(1f))
                StatCard("Belum", summary.uncounted, Orange, Modifier.weight(1f))
                StatCard("Asing", summary.unregistered, Color.Gray, Modifier.weight(1f))
            }
            LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterChip(filter == null, { vm.filter.value = null }, { Text("Semua (${summary.total})") }) }
                items(RowStatus.entries) { st ->
                    FilterChip(filter == st, { vm.filter.value = if (filter == st) null else st }, { Text(st.label) })
                }
            }
            HorizontalDivider(Modifier.padding(top = 8.dp))
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(rows, key = { it.barcode + it.status }) { ReportItem(it); HorizontalDivider() }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: Int, color: Color, modifier: Modifier) {
    Card(modifier) {
        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value.toString(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = color)
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun ReportItem(r: ReportRow) {
    val color = when (r.status) {
        RowStatus.MATCH -> Green
        RowStatus.DIFF -> MaterialTheme.colorScheme.error
        RowStatus.UNCOUNTED -> Orange
        RowStatus.UNREGISTERED -> Color.Gray
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(r.name ?: "(tidak terdaftar)", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(r.barcode, style = MaterialTheme.typography.bodySmall)
            Text(
                "Sistem: ${r.systemQty?.fmt() ?: "-"}  •  Fisik: ${r.counted?.fmt() ?: "-"} ${r.unit.orEmpty()}",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            val diff = r.difference
            Text(
                when {
                    diff == null -> "-"
                    diff > 0 -> "+${diff.fmt()}"
                    else -> diff.fmt()
                },
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color,
            )
            Text(r.status.label, style = MaterialTheme.typography.labelSmall, color = color)
        }
    }
}
