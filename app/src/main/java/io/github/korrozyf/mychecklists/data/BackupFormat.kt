package io.github.korrozyf.mychecklists.data

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Reasons why a file cannot be imported. The UI maps them to localized messages. */
class ImportException(val reason: Reason, cause: Throwable? = null) : Exception(reason.name, cause) {
    enum class Reason { NOT_A_CHECKLIST_FILE, NEWER_FORMAT, INVALID_CONTENT }
}

object BackupFormat {
    /** Lenient reader/writer shared by the storage file and the export files. */
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
    }
    private val prettyJson = Json(json) { prettyPrint = true }

    fun encode(checklists: List<Checklist>, now: Long): String =
        prettyJson.encodeToString(ExportFile.serializer(), ExportFile(exportedAt = now, checklists = checklists))

    @Throws(ImportException::class)
    fun decode(text: String): List<Checklist> {
        val root = try {
            json.parseToJsonElement(text).jsonObject
        } catch (e: Exception) {
            throw ImportException(ImportException.Reason.NOT_A_CHECKLIST_FILE, e)
        }
        val app = root["app"]?.jsonPrimitive?.content
        if (app != ExportFile.APP_ID) throw ImportException(ImportException.Reason.NOT_A_CHECKLIST_FILE)
        val version = try {
            root["formatVersion"]?.jsonPrimitive?.int
        } catch (e: Exception) {
            null
        } ?: throw ImportException(ImportException.Reason.INVALID_CONTENT)
        if (version > ExportFile.FORMAT_VERSION) throw ImportException(ImportException.Reason.NEWER_FORMAT)
        return try {
            json.decodeFromJsonElement(ExportFile.serializer(), root).checklists
        } catch (e: SerializationException) {
            throw ImportException(ImportException.Reason.INVALID_CONTENT, e)
        } catch (e: IllegalArgumentException) {
            throw ImportException(ImportException.Reason.INVALID_CONTENT, e)
        }
    }
}
