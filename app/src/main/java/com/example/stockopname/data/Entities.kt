package com.example.stockopname.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlin.math.abs

/** Master barang. Barcode dipakai sebagai kunci unik. */
@Entity(tableName = "items")
data class Item(
    @PrimaryKey val barcode: String,
    val name: String,
    val unit: String = "PCS",
    /** Stok menurut sistem / pembukuan. */
    val systemQty: Double = 0.0,
)

/** Satu kegiatan stock opname (mis. "Opname Gudang A - Desember"). */
@Entity(tableName = "sessions")
data class OpnameSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val location: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val closed: Boolean = false,
)

/** Hasil hitung fisik per barcode dalam satu sesi. */
@Entity(
    tableName = "counts",
    primaryKeys = ["sessionId", "barcode"],
    foreignKeys = [
        ForeignKey(
            entity = OpnameSession::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("barcode")],
)
data class CountEntry(
    val sessionId: Long,
    val barcode: String,
    val qty: Double,
    val updatedAt: Long = System.currentTimeMillis(),
)

/** Satu catatan riwayat scan: kapan, barang apa, berapa. */
@Entity(
    tableName = "scan_logs",
    foreignKeys = [
        ForeignKey(
            entity = OpnameSession::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("sessionId")],
)
data class ScanLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val barcode: String,
    val name: String?,
    /** Jumlah pada scan ini. */
    val qty: Double,
    /** Total fisik setelah scan ini. */
    val total: Double,
    /** "Tambah" atau "Set total". */
    val mode: String,
    val time: Long = System.currentTimeMillis(),
)

data class SessionSummary(
    @Embedded val session: OpnameSession,
    val itemCount: Int,
    val totalQty: Double,
)

enum class RowStatus(val label: String) {
    MATCH("Sesuai"),
    DIFF("Selisih"),
    UNCOUNTED("Belum dihitung"),
    UNREGISTERED("Tidak terdaftar"),
}

/** Gabungan master barang + hasil hitung untuk tampilan & laporan. */
data class ReportRow(
    val barcode: String,
    val name: String?,
    val unit: String?,
    val systemQty: Double?,
    val counted: Double?,
    val updatedAt: Long?,
) {
    val difference: Double?
        get() = counted?.let { it - (systemQty ?: 0.0) }

    val status: RowStatus
        get() = when {
            name == null -> RowStatus.UNREGISTERED
            counted == null -> RowStatus.UNCOUNTED
            abs(difference ?: 0.0) < 1e-9 -> RowStatus.MATCH
            else -> RowStatus.DIFF
        }
}
