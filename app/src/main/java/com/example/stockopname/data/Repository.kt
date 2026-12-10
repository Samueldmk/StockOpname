package com.example.stockopname.data

class Repository(db: AppDatabase) {
    private val items = db.itemDao()
    private val sessions = db.sessionDao()
    private val counts = db.countDao()
    private val logs = db.scanLogDao()

    // Master barang
    fun searchItems(q: String) = items.search(q)
    suspend fun findItem(barcode: String) = items.find(barcode)
    suspend fun allItems() = items.all()
    suspend fun saveItem(item: Item) = items.upsert(item)
    suspend fun saveItems(list: List<Item>) = items.upsertAll(list)
    suspend fun deleteItem(item: Item) = items.delete(item)

    // Sesi opname
    fun sessionSummaries() = sessions.summaries()
    fun observeSession(id: Long) = sessions.observe(id)
    suspend fun createSession(name: String, location: String) =
        sessions.insert(OpnameSession(name = name, location = location))
    suspend fun updateSession(s: OpnameSession) = sessions.update(s)
    suspend fun deleteSession(s: OpnameSession) = sessions.delete(s)

    // Hitung fisik
    suspend fun currentCount(sessionId: Long, barcode: String) =
        counts.get(sessionId, barcode)?.qty ?: 0.0
    suspend fun addCount(sessionId: Long, barcode: String, delta: Double) =
        counts.add(sessionId, barcode, delta)
    suspend fun setCount(sessionId: Long, barcode: String, qty: Double) =
        counts.put(CountEntry(sessionId, barcode, qty))
    suspend fun removeCount(sessionId: Long, barcode: String) = counts.remove(sessionId, barcode)
    fun scanned(sessionId: Long) = counts.scanned(sessionId)
    fun report(sessionId: Long) = counts.report(sessionId)

    // Riwayat scan
    suspend fun logScan(log: ScanLog) = logs.insert(log)
    fun scanLogs(sessionId: Long) = logs.observe(sessionId)
    suspend fun allScanLogs(sessionId: Long) = logs.all(sessionId)
}
