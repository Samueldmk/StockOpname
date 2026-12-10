package com.example.stockopname.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ItemDao {
    @Query(
        "SELECT * FROM items WHERE name LIKE '%' || :q || '%' OR barcode LIKE '%' || :q || '%' " +
            "ORDER BY name COLLATE NOCASE"
    )
    fun search(q: String): Flow<List<Item>>

    @Query("SELECT * FROM items WHERE barcode = :barcode LIMIT 1")
    suspend fun find(barcode: String): Item?

    @Query("SELECT * FROM items ORDER BY name COLLATE NOCASE")
    suspend fun all(): List<Item>

    @Upsert
    suspend fun upsert(item: Item)

    @Upsert
    suspend fun upsertAll(items: List<Item>)

    @Delete
    suspend fun delete(item: Item)
}

@Dao
interface SessionDao {
    @Insert
    suspend fun insert(session: OpnameSession): Long

    @Update
    suspend fun update(session: OpnameSession)

    @Delete
    suspend fun delete(session: OpnameSession)

    @Query("SELECT * FROM sessions WHERE id = :id")
    fun observe(id: Long): Flow<OpnameSession?>

    @Query(
        "SELECT s.*, " +
            "(SELECT COUNT(*) FROM counts c WHERE c.sessionId = s.id) AS itemCount, " +
            "(SELECT COALESCE(SUM(c.qty), 0) FROM counts c WHERE c.sessionId = s.id) AS totalQty " +
            "FROM sessions s ORDER BY s.createdAt DESC"
    )
    fun summaries(): Flow<List<SessionSummary>>
}

@Dao
abstract class CountDao {
    @Query("SELECT * FROM counts WHERE sessionId = :sessionId AND barcode = :barcode")
    abstract suspend fun get(sessionId: Long, barcode: String): CountEntry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun put(entry: CountEntry)

    @Query("DELETE FROM counts WHERE sessionId = :sessionId AND barcode = :barcode")
    abstract suspend fun remove(sessionId: Long, barcode: String)

    /** Menambah jumlah hitung secara atomik, mengembalikan total baru. */
    @Transaction
    open suspend fun add(sessionId: Long, barcode: String, delta: Double): Double {
        val total = (get(sessionId, barcode)?.qty ?: 0.0) + delta
        put(CountEntry(sessionId, barcode, total))
        return total
    }

    /** Barang yang sudah discan dalam sesi, terbaru di atas. */
    @Query(
        "SELECT c.barcode, i.name, i.unit, i.systemQty, c.qty AS counted, c.updatedAt " +
            "FROM counts c LEFT JOIN items i ON i.barcode = c.barcode " +
            "WHERE c.sessionId = :sessionId ORDER BY c.updatedAt DESC"
    )
    abstract fun scanned(sessionId: Long): Flow<List<ReportRow>>

    /** Semua barang master + barcode tak terdaftar yang ikut terhitung. */
    @Query(
        "SELECT i.barcode, i.name, i.unit, i.systemQty, c.qty AS counted, c.updatedAt " +
            "FROM items i LEFT JOIN counts c ON c.barcode = i.barcode AND c.sessionId = :sessionId " +
            "UNION ALL " +
            "SELECT c.barcode, NULL, NULL, NULL, c.qty, c.updatedAt FROM counts c " +
            "WHERE c.sessionId = :sessionId AND c.barcode NOT IN (SELECT barcode FROM items)"
    )
    abstract fun report(sessionId: Long): Flow<List<ReportRow>>
}

@Dao
interface ScanLogDao {
    @Insert
    suspend fun insert(log: ScanLog)

    @Query("SELECT * FROM scan_logs WHERE sessionId = :sessionId ORDER BY time DESC, id DESC")
    fun observe(sessionId: Long): Flow<List<ScanLog>>

    @Query("SELECT * FROM scan_logs WHERE sessionId = :sessionId ORDER BY time ASC, id ASC")
    suspend fun all(sessionId: Long): List<ScanLog>
}
