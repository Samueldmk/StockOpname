package com.example.stockopname.ui

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.stockopname.StockOpnameApp
import com.example.stockopname.data.Item
import com.example.stockopname.data.OpnameSession
import com.example.stockopname.data.ReportRow
import com.example.stockopname.data.Repository
import com.example.stockopname.data.RowStatus
import com.example.stockopname.data.ScanLog
import com.example.stockopname.util.Csv
import com.example.stockopname.util.scanLogsCsv
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object AppViewModels {
    val Factory = viewModelFactory {
        initializer { SessionsViewModel(repo()) }
        initializer { ItemsViewModel(repo()) }
        initializer { SessionViewModel(createSavedStateHandle(), repo()) }
        initializer { ReportViewModel(createSavedStateHandle(), repo()) }
    }

    private fun CreationExtras.repo(): Repository = (this[APPLICATION_KEY] as StockOpnameApp).repository
}

private fun <T> kotlinx.coroutines.flow.Flow<T>.state(vm: ViewModel, initial: T): StateFlow<T> =
    stateIn(vm.viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

// ---------------------------------------------------------------- Daftar sesi
class SessionsViewModel(private val repo: Repository) : ViewModel() {
    val sessions = repo.sessionSummaries().state(this, emptyList())

    fun create(name: String, location: String, onCreated: (Long) -> Unit) = viewModelScope.launch {
        onCreated(repo.createSession(name.trim(), location.trim()))
    }

    fun delete(s: OpnameSession) = viewModelScope.launch { repo.deleteSession(s) }
}

// ---------------------------------------------------------------- Master barang
@OptIn(ExperimentalCoroutinesApi::class)
class ItemsViewModel(private val repo: Repository) : ViewModel() {
    val query = MutableStateFlow("")
    val items = query.flatMapLatest { repo.searchItems(it.trim()) }.state(this, emptyList())

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    fun save(item: Item) = viewModelScope.launch { repo.saveItem(item) }
    fun delete(item: Item) = viewModelScope.launch { repo.deleteItem(item) }

    fun importCsv(resolver: ContentResolver, uri: Uri) = viewModelScope.launch {
        val result = runCatching {
            withContext(Dispatchers.IO) {
                val text = resolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                Csv.parseItems(text).also { repo.saveItems(it) }
            }
        }
        _messages.emit(
            result.fold(
                onSuccess = { "${it.size} barang berhasil diimpor" },
                onFailure = { "Gagal impor: ${it.message}" },
            )
        )
    }

    suspend fun exportCsv(): String = Csv.itemsCsv(repo.allItems())
}

// ---------------------------------------------------------------- Sesi scan
sealed interface SessionDialog {
    /** Barcode belum ada di master barang. */
    data class Unknown(val barcode: String) : SessionDialog

    /** Input jumlah. [replace] = true → set total; false → tambahkan. */
    data class Qty(
        val barcode: String,
        val name: String,
        val current: Double,
        val replace: Boolean,
        /** true = muncul karena barcode discan (dicatat di riwayat). */
        val fromScan: Boolean = false,
    ) : SessionDialog
}

data class LastScan(
    val barcode: String,
    val name: String?,
    val total: Double,
    val ok: Boolean,
    val time: Long = System.currentTimeMillis(),
)

class SessionViewModel(saved: SavedStateHandle, private val repo: Repository) : ViewModel() {
    val sessionId: Long = checkNotNull(saved["id"])

    val session = repo.observeSession(sessionId).state(this, null)
    val rows = repo.scanned(sessionId).state(this, emptyList())
    val logs = repo.scanLogs(sessionId).state(this, emptyList<ScanLog>())

    /** Catat ke riwayat scan dengan waktu saat ini. */
    private suspend fun log(barcode: String, name: String?, qty: Double, total: Double, mode: String = "Tambah") {
        repo.logScan(ScanLog(sessionId = sessionId, barcode = barcode, name = name, qty = qty, total = total, mode = mode))
    }

    suspend fun exportLogs(): Pair<String, String>? {
        val s = session.value ?: return null
        return "riwayat_scan_${s.name}_${s.id}.csv" to scanLogsCsv(s, repo.allScanLogs(sessionId))
    }

    /** true = setiap scan menanyakan jumlah; false = otomatis +1. */
    val askQty = MutableStateFlow(false)
    val dialog = MutableStateFlow<SessionDialog?>(null)
    val lastScan = MutableStateFlow<LastScan?>(null)

    private val _beep = MutableSharedFlow<Boolean>(extraBufferCapacity = 4)
    val beep = _beep.asSharedFlow()

    fun onCode(raw: String) {
        val code = raw.trim()
        if (code.isEmpty() || dialog.value != null || session.value?.closed == true) return
        viewModelScope.launch {
            val item = repo.findItem(code)
            when {
                item == null -> {
                    _beep.emit(false)
                    lastScan.value = LastScan(code, null, repo.currentCount(sessionId, code), ok = false)
                    dialog.value = SessionDialog.Unknown(code)
                }
                askQty.value -> {
                    _beep.emit(true)
                    dialog.value = SessionDialog.Qty(code, item.name, repo.currentCount(sessionId, code), replace = false, fromScan = true)
                }
                else -> {
                    val total = repo.addCount(sessionId, code, 1.0)
                    log(code, item.name, 1.0, total)
                    _beep.emit(true)
                    lastScan.value = LastScan(code, item.name, total, ok = true)
                }
            }
        }
    }

    fun editRow(row: ReportRow) {
        dialog.value = SessionDialog.Qty(row.barcode, row.name ?: row.barcode, row.counted ?: 0.0, replace = true)
    }

    fun submitQty(barcode: String, qty: Double, replace: Boolean, fromScan: Boolean = false) = viewModelScope.launch {
        val total = if (replace) qty.also { repo.setCount(sessionId, barcode, it) }
        else repo.addCount(sessionId, barcode, qty)
        val name = repo.findItem(barcode)?.name
        if (fromScan) log(barcode, name, qty, total, if (replace) "Set total" else "Tambah")
        lastScan.value = LastScan(barcode, name, total, ok = true)
        dialog.value = null
    }

    fun registerAndCount(item: Item, qty: Double) = viewModelScope.launch {
        repo.saveItem(item)
        val total = repo.addCount(sessionId, item.barcode, qty)
        log(item.barcode, item.name, qty, total)
        lastScan.value = LastScan(item.barcode, item.name, total, ok = true)
        dialog.value = null
    }

    fun countUnregistered(barcode: String, qty: Double) = viewModelScope.launch {
        val total = repo.addCount(sessionId, barcode, qty)
        log(barcode, null, qty, total)
        lastScan.value = LastScan(barcode, null, total, ok = true)
        dialog.value = null
    }

    fun remove(barcode: String) = viewModelScope.launch {
        repo.removeCount(sessionId, barcode)
        dialog.value = null
    }

    fun dismissDialog() { dialog.value = null }

    fun setClosed(closed: Boolean) = viewModelScope.launch {
        session.value?.let { repo.updateSession(it.copy(closed = closed)) }
    }
}

// ---------------------------------------------------------------- Laporan
data class ReportSummary(
    val total: Int = 0,
    val match: Int = 0,
    val diff: Int = 0,
    val uncounted: Int = 0,
    val unregistered: Int = 0,
)

class ReportViewModel(saved: SavedStateHandle, private val repo: Repository) : ViewModel() {
    private val sessionId: Long = checkNotNull(saved["id"])
    val session = repo.observeSession(sessionId).state(this, null)
    val filter = MutableStateFlow<RowStatus?>(null)

    private val all = repo.report(sessionId)

    val summary = all.combine(filter) { rows, _ ->
        ReportSummary(
            total = rows.size,
            match = rows.count { it.status == RowStatus.MATCH },
            diff = rows.count { it.status == RowStatus.DIFF },
            uncounted = rows.count { it.status == RowStatus.UNCOUNTED },
            unregistered = rows.count { it.status == RowStatus.UNREGISTERED },
        )
    }.state(this, ReportSummary())

    val rows = all.combine(filter) { rows, f ->
        rows.filter { f == null || it.status == f }
            .sortedWith(compareBy<ReportRow>({ priority(it.status) }, { it.name ?: it.barcode }))
    }.state(this, emptyList())

    private fun priority(s: RowStatus) = when (s) {
        RowStatus.DIFF -> 0
        RowStatus.UNREGISTERED -> 1
        RowStatus.UNCOUNTED -> 2
        RowStatus.MATCH -> 3
    }

    suspend fun exportCsv(): Pair<String, String>? {
        val s = session.value ?: return null
        val rows = all.first().sortedBy { it.name ?: it.barcode }
        return "opname_${s.name}_${s.id}.csv" to Csv.reportCsv(s, rows)
    }
}
