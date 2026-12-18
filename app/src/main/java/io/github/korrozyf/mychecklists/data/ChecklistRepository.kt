package io.github.korrozyf.mychecklists.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Single source of truth for all checklists. Data lives in memory as a [StateFlow] and is
 * persisted to one JSON file on the device (no account, no network).
 */
class ChecklistRepository(
    private val file: File,
    private val scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val lock = Any()
    private val writeMutex = Mutex()
    private val _data = MutableStateFlow(load())
    val data: StateFlow<AppData> = _data.asStateFlow()

    private val listeners = CopyOnWriteArrayList<(old: AppData, new: AppData) -> Unit>()

    fun addListener(listener: (old: AppData, new: AppData) -> Unit) {
        listeners += listener
    }

    fun checklist(id: String): Checklist? = _data.value.checklists.find { it.id == id }

    private fun load(): AppData {
        if (!file.exists()) return AppData()
        return try {
            BackupFormat.json.decodeFromString(AppData.serializer(), file.readText())
        } catch (e: Exception) {
            // Keep the unreadable file aside instead of silently overwriting it.
            file.copyTo(File(file.parentFile, file.name + ".corrupt-" + clock()), overwrite = true)
            AppData()
        }
    }

    private fun mutate(transform: (AppData) -> AppData): Job? {
        val old: AppData
        val new: AppData
        synchronized(lock) {
            old = _data.value
            new = transform(old)
            if (new == old) return null
            _data.value = new
        }
        listeners.forEach { runCatching { it(old, new) } }
        return scope.launch(Dispatchers.IO) { save() }
    }

    /** Writes the latest state atomically (temporary file then rename). */
    suspend fun save() {
        writeMutex.withLock {
            val snapshot = _data.value
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(BackupFormat.json.encodeToString(AppData.serializer(), snapshot))
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
        }
    }

    private fun updateChecklist(id: String, transform: (Checklist) -> Checklist): Job? = mutate { d ->
        d.copy(checklists = d.checklists.map { if (it.id == id) transform(it) else it })
    }

    // ---- Checklists ----

    fun createChecklist(title: String, emoji: String?, color: String?): String {
        val now = clock()
        val id = ChecklistLogic.newId()
        mutate { d ->
            d.copy(
                checklists = d.checklists + Checklist(
                    id = id,
                    title = title.trim(),
                    emoji = emoji,
                    color = color,
                    createdAt = now,
                    position = ChecklistLogic.nextChecklistPosition(d.checklists),
                ),
            )
        }
        return id
    }

    fun updateChecklistDetails(id: String, title: String, emoji: String?, color: String?) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        updateChecklist(id) { it.copy(title = clean, emoji = emoji, color = color, updatedAt = clock()) }
    }

    fun deleteChecklist(id: String): Checklist? {
        val removed = checklist(id)
        mutate { d -> d.copy(checklists = d.checklists.filterNot { it.id == id }) }
        return removed
    }

    fun restoreChecklist(checklist: Checklist) {
        mutate { d -> if (d.checklists.any { it.id == checklist.id }) d else d.copy(checklists = d.checklists + checklist) }
    }

    fun duplicateChecklist(id: String, newTitle: String): String? {
        val source = checklist(id) ?: return null
        var newId: String? = null
        mutate { d ->
            val copy = ChecklistLogic.duplicate(source, newTitle, clock(), ChecklistLogic.nextChecklistPosition(d.checklists))
            newId = copy.id
            d.copy(checklists = d.checklists + copy)
        }
        return newId
    }

    fun reorderChecklists(orderedIds: List<String>) = mutate { d ->
        val pos = orderedIds.withIndex().associate { (i, id) -> id to i.toLong() }
        d.copy(checklists = d.checklists.map { c -> pos[c.id]?.let { c.copy(position = it) } ?: c })
    }

    fun setSortMode(id: String, mode: SortMode) = updateChecklist(id) { it.copy(sortMode = mode) }

    fun setCheckedCollapsed(id: String, collapsed: Boolean) = updateChecklist(id) { it.copy(checkedCollapsed = collapsed) }

    fun setReminder(id: String, reminder: Reminder?) = updateChecklist(id) { it.copy(reminder = reminder) }

    // ---- Items ----

    fun addItem(checklistId: String, text: String) = updateChecklist(checklistId) { ChecklistLogic.addItem(it, text, clock()) }

    fun editItem(checklistId: String, itemId: String, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        updateChecklist(checklistId) { c ->
            c.copy(items = c.items.map { if (it.id == itemId) it.copy(text = clean) else it }, updatedAt = clock())
        }
    }

    fun setChecked(checklistId: String, itemId: String, checked: Boolean) =
        updateChecklist(checklistId) { ChecklistLogic.setChecked(it, itemId, checked, clock()) }

    /** Toggles an item and waits until the change is written; used by the widget. */
    suspend fun toggleAndSave(checklistId: String, itemId: String) {
        val item = checklist(checklistId)?.items?.find { it.id == itemId } ?: return
        setChecked(checklistId, itemId, !item.checked)?.join()
    }

    fun deleteItem(checklistId: String, itemId: String): ChecklistItem? {
        val removed = checklist(checklistId)?.items?.find { it.id == itemId }
        updateChecklist(checklistId) { c -> c.copy(items = c.items.filterNot { it.id == itemId }, updatedAt = clock()) }
        return removed
    }

    fun restoreItem(checklistId: String, item: ChecklistItem) = updateChecklist(checklistId) { c ->
        if (c.items.any { it.id == item.id }) c else c.copy(items = c.items + item, updatedAt = clock())
    }

    fun uncheckAll(checklistId: String) = updateChecklist(checklistId) { ChecklistLogic.uncheckAll(it, clock()) }

    fun removeChecked(checklistId: String) = updateChecklist(checklistId) { ChecklistLogic.removeChecked(it, clock()) }

    fun applyManualOrder(checklistId: String, orderedIds: List<String>) =
        updateChecklist(checklistId) { ChecklistLogic.applyManualOrder(it, orderedIds, clock()) }

    // ---- Import / export ----

    fun exportJson(ids: Collection<String>? = null): String {
        val all = ChecklistLogic.orderedChecklists(_data.value.checklists)
        return BackupFormat.encode(if (ids == null) all else all.filter { it.id in ids }, clock())
    }

    /** Adds the checklists of a file next to the existing ones. Returns how many were added. */
    fun importChecklists(imported: List<Checklist>): Int {
        mutate { d ->
            val prepared = ChecklistLogic.prepareImport(imported, ChecklistLogic.nextChecklistPosition(d.checklists), clock())
            d.copy(checklists = d.checklists + prepared)
        }
        return imported.size
    }

    /** Replaces every checklist by the content of a backup. */
    fun replaceAll(checklists: List<Checklist>): Job? = mutate {
        AppData(checklists = ChecklistLogic.prepareImport(checklists, 0, clock()))
    }

    /** Moves a repeating reminder to its next occurrence, or clears a past one-time reminder. */
    fun advanceReminder(checklistId: String) = updateChecklist(checklistId) { c ->
        c.copy(reminder = c.reminder?.let { ChecklistLogic.nextReminder(it, clock()) })
    }
}
