package io.github.korrozyf.mychecklists.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import io.github.korrozyf.mychecklists.R
import java.io.File

object Sharing {
    fun shareText(context: Context, subject: String, text: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(send, context.getString(R.string.share_with)))
    }

    /** Shares a JSON export through the system share sheet (messaging apps, e-mail, Drive...). */
    fun shareJsonFile(context: Context, fileName: String, json: String) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, fileName)
        file.writeText(json)
        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, context.getString(R.string.share_with)))
    }

    fun safeFileName(title: String): String {
        val base = title.trim().replace(Regex("[^\\p{L}\\p{N}._-]+"), "-").trim('-').take(40)
        return (if (base.isEmpty()) "checklist" else base) + ".mychecklists.json"
    }
}
