package io.github.korrozyf.mychecklists.ui

import android.content.Context
import android.net.Uri
import io.github.korrozyf.mychecklists.R
import io.github.korrozyf.mychecklists.data.BackupFormat
import io.github.korrozyf.mychecklists.data.Checklist
import io.github.korrozyf.mychecklists.data.ImportException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface ReadResult {
    data class Success(val checklists: List<Checklist>) : ReadResult
    data class Failure(val messageRes: Int) : ReadResult
}

private const val MAX_IMPORT_BYTES = 10 * 1024 * 1024

suspend fun readChecklistFile(context: Context, uri: Uri): ReadResult = withContext(Dispatchers.IO) {
    try {
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val buffer = input.readBytes()
            if (buffer.size > MAX_IMPORT_BYTES) return@withContext ReadResult.Failure(R.string.import_error_invalid)
            buffer
        } ?: return@withContext ReadResult.Failure(R.string.import_error_read)
        val list = BackupFormat.decode(bytes.toString(Charsets.UTF_8))
        if (list.isEmpty()) ReadResult.Failure(R.string.import_error_empty) else ReadResult.Success(list)
    } catch (e: ImportException) {
        ReadResult.Failure(
            when (e.reason) {
                ImportException.Reason.NOT_A_CHECKLIST_FILE -> R.string.import_error_not_ours
                ImportException.Reason.NEWER_FORMAT -> R.string.import_error_newer
                ImportException.Reason.INVALID_CONTENT -> R.string.import_error_invalid
            },
        )
    } catch (e: Exception) {
        ReadResult.Failure(R.string.import_error_read)
    }
}

suspend fun writeTextToUri(context: Context, uri: Uri, text: String): Boolean = withContext(Dispatchers.IO) {
    try {
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) } != null
    } catch (e: Exception) {
        false
    }
}
