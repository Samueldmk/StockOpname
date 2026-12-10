package com.example.stockopname.util

import com.example.stockopname.data.Item
import com.example.stockopname.data.OpnameSession
import com.example.stockopname.data.ReportRow
import com.example.stockopname.data.ScanLog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Csv {
    /** Pemisah ';' agar langsung rapi dibuka di Excel berbahasa Indonesia. */
    const val SEP = ';'

    fun parseLine(line: String, sep: Char): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var quoted = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                quoted && ch == '"' && i + 1 < line.length && line[i + 1] == '"' -> { sb.append('"'); i++ }
                ch == '"' -> quoted = !quoted
                ch == sep && !quoted -> { out += sb.toString().trim(); sb.clear() }
                else -> sb.append(ch)
            }
            i++
        }
        out += sb.toString().trim()
        return out
    }

    private fun esc(v: String): String =
        if (v.any { it == SEP || it == '"' || it == '\n' || it == ',' }) "\"" + v.replace("\"", "\"\"") + "\"" else v

    private fun row(vararg cells: String) = cells.joinToString(SEP.toString()) { esc(it) }

    fun parseNumber(s: String): Double? =
        s.trim().replace(" ", "").replace(',', '.').toDoubleOrNull()

    /**
     * Format impor master barang (pemisah ; , atau tab terdeteksi otomatis):
     *   barcode;nama;satuan;stok_sistem
     * Baris header boleh ada atau tidak.
     */
    fun parseItems(text: String): List<Item> {
        val lines = text.removePrefix("﻿").lines().filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()
        val first = lines.first()
        val sep = listOf(';', '\t', ',').maxBy { c -> first.count { it == c } }
        return lines.mapIndexedNotNull { idx, line ->
            val c = parseLine(line, sep)
            val barcode = c.getOrNull(0).orEmpty()
            if (barcode.isEmpty()) return@mapIndexedNotNull null
            if (idx == 0 && barcode.lowercase().let { "barcode" in it || "kode" in it || "sku" in it }) {
                return@mapIndexedNotNull null
            }
            Item(
                barcode = barcode,
                name = c.getOrNull(1).orEmpty().ifEmpty { barcode },
                unit = c.getOrNull(2).orEmpty().ifEmpty { "PCS" },
                systemQty = c.getOrNull(3)?.let(::parseNumber) ?: 0.0,
            )
        }
    }

    fun itemsCsv(items: List<Item>): String = buildString {
        append('﻿')
        appendLine(row("barcode", "nama", "satuan", "stok_sistem"))
        items.forEach { appendLine(row(it.barcode, it.name, it.unit, it.systemQty.fmt())) }
    }

    fun reportCsv(session: OpnameSession, rows: List<ReportRow>): String = buildString {
        val df = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("id", "ID"))
        val dfs = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale("id", "ID"))
        append('﻿')
        appendLine(row("Sesi", session.name))
        appendLine(row("Lokasi", session.location))
        appendLine(row("Tanggal", df.format(Date(session.createdAt))))
        appendLine()
        appendLine(row("barcode", "nama", "satuan", "stok_sistem", "stok_fisik", "selisih", "status", "waktu_scan_terakhir"))
        rows.forEach { r ->
            appendLine(
                row(
                    r.barcode,
                    r.name ?: "(tidak terdaftar)",
                    r.unit.orEmpty(),
                    r.systemQty?.fmt().orEmpty(),
                    r.counted?.fmt().orEmpty(),
                    r.difference?.fmt().orEmpty(),
                    r.status.label,
                    r.updatedAt?.let { dfs.format(Date(it)) }.orEmpty(),
                )
            )
        }
    }
}

/** Riwayat scan lengkap, urut dari scan paling awal. */
fun scanLogsCsv(session: OpnameSession, logs: List<ScanLog>): String = buildString {
    val dfs = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale("id", "ID"))
    append('\uFEFF')
    appendLine(listOf("Sesi", session.name).joinToString(";"))
    appendLine(listOf("Lokasi", session.location).joinToString(";"))
    appendLine()
    appendLine("waktu_scan;barcode;nama;jumlah;mode;total_fisik")
    logs.forEach { l ->
        appendLine(
            listOf(
                dfs.format(Date(l.time)),
                l.barcode,
                l.name ?: "(tidak terdaftar)",
                l.qty.fmt(),
                l.mode,
                l.total.fmt(),
            ).joinToString(";") { v ->
                if (v.any { it == ';' || it == '"' || it == '\n' || it == ',' }) "\"" + v.replace("\"", "\"\"") + "\"" else v
            }
        )
    }
}

/** Jam saja, mis. 08:10:23 */
fun Long.clock(): String = SimpleDateFormat("HH:mm:ss", Locale("id", "ID")).format(Date(this))

/** Tanggal + jam singkat, mis. 10/12 08:10 */
fun Long.shortTime(): String = SimpleDateFormat("dd/MM HH:mm", Locale("id", "ID")).format(Date(this))

/** 5.0 -> "5", 2.5 -> "2.5" */
fun Double.fmt(): String =
    if (this % 1.0 == 0.0) toLong().toString()
    else String.format(Locale.US, "%.3f", this).trimEnd('0').trimEnd('.')
