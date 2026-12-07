package com.example.stockopname.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

/** Simpan CSV ke cache lalu buka menu bagikan (WhatsApp, Email, Drive, File, dsb.). */
fun shareCsv(context: Context, fileName: String, content: String) {
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]+"), "_")
    val file = File(dir, safeName).apply { writeText(content, Charsets.UTF_8) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/csv"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, safeName)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "Bagikan $safeName"))
}
