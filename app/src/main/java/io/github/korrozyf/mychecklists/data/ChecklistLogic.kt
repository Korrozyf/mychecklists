package io.github.korrozyf.mychecklists.data

import java.text.Collator
import java.util.Locale
import java.util.UUID

/** Items of a checklist split into the two displayed sections. */
data class Sections(val todo: List<ChecklistItem>, val checked: List<ChecklistItem>)

/** Pure functions holding the business rules. They are unit tested on the JVM. */
object ChecklistLogic {

    fun newId(): String = UUID.randomUUID().toString()

    private fun collator(locale: Locale): Collator =
        Collator.getInstance(locale).apply { strength = Collator.PRIMARY }

    fun sortItems(items: List<ChecklistItem>, mode: SortMode, locale: Locale = Locale.getDefault()): List<ChecklistItem> =
        when (mode) {
            SortMode.CREATION -> items.sortedWith(compareBy<ChecklistItem> { it.createdAt }.thenBy { it.position })
            SortMode.MANUAL -> items.sortedWith(compareBy<ChecklistItem> { it.position }.thenBy { it.createdAt })
            SortMode.ALPHABETICAL -> {
                val c = collator(locale)
                items.sortedWith { a, b ->
                    val r = c.compare(a.text.trim(), b.text.trim())
                    if (r != 0) r else a.createdAt.compareTo(b.createdAt)
                }
            }
        }

    /** Unchecked items go to the top section, checked items to the bottom section; both use the sort mode. */
    fun sections(checklist: Checklist, locale: Locale = Locale.getDefault()): Sections {
        val (checked, todo) = checklist.items.partition { it.checked }
        return Sections(
            todo = sortItems(todo, checklist.sortMode, locale),
            checked = sortItems(checked, checklist.sortMode, locale),
        )
    }

    fun nextPosition(items: List<ChecklistItem>): Long = (items.maxOfOrNull { it.position } ?: -1L) + 1L

    fun addItem(checklist: Checklist, text: String, now: Long, id: String = newId()): Checklist {
        val clean = text.trim()
        if (clean.isEmpty()) return checklist
        val item = ChecklistItem(id = id, text = clean, createdAt = now, position = nextPosition(checklist.items))
        return checklist.copy(items = checklist.items + item, updatedAt = now)
    }

    fun setChecked(checklist: Checklist, itemId: String, checked: Boolean, now: Long): Checklist =
        checklist.copy(
            items = checklist.items.map {
                if (it.id == itemId) it.copy(checked = checked, checkedAt = if (checked) now else null) else it
            },
            updatedAt = now,
        )

    fun uncheckAll(checklist: Checklist, now: Long): Checklist =
        checklist.copy(items = checklist.items.map { it.copy(checked = false, checkedAt = null) }, updatedAt = now)

    fun removeChecked(checklist: Checklist, now: Long): Checklist =
        checklist.copy(items = checklist.items.filterNot { it.checked }, updatedAt = now)

    /**
     * Switches the checklist to manual order using [orderedIds] (typically the to-do section followed by
     * the checked section, as displayed). Items missing from the list keep their relative order at the end.
     */
    fun applyManualOrder(checklist: Checklist, orderedIds: List<String>, now: Long): Checklist {
        val rank = HashMap<String, Long>()
        orderedIds.forEach { id -> if (id !in rank && checklist.items.any { it.id == id }) rank[id] = rank.size.toLong() }
        checklist.items.filter { it.id !in rank }.sortedBy { it.position }.forEach { rank[it.id] = rank.size.toLong() }
        return checklist.copy(
            items = checklist.items.map { it.copy(position = rank.getValue(it.id)) },
            sortMode = SortMode.MANUAL,
            updatedAt = now,
        )
    }

    /** Moves an element of [list] from index [from] to index [to]. */
    fun <T> move(list: List<T>, from: Int, to: Int): List<T> {
        if (from == to || from !in list.indices || to !in list.indices) return list
        val m = list.toMutableList()
        val e = m.removeAt(from)
        m.add(to, e)
        return m
    }

    /** Copy usable as a template: new identifiers, every item unchecked, no reminder. */
    fun duplicate(source: Checklist, newTitle: String, now: Long, position: Long): Checklist =
        source.copy(
            id = newId(),
            title = newTitle,
            createdAt = now,
            updatedAt = now,
            position = position,
            reminder = null,
            items = source.items.map { it.copy(id = newId(), checked = false, checkedAt = null) },
        )

    /** Re-identifies imported checklists so they never collide with existing ones. */
    fun prepareImport(imported: List<Checklist>, firstPosition: Long, now: Long): List<Checklist> =
        imported.mapIndexed { i, c ->
            c.copy(
                id = newId(),
                title = c.title.trim().ifEmpty { "Checklist" },
                position = firstPosition + i,
                updatedAt = now,
                reminder = c.reminder?.takeIf { it.at > now || it.repeat != ReminderRepeat.NONE },
                items = c.items.filter { it.text.isNotBlank() }.map { it.copy(id = newId()) },
            )
        }

    fun nextChecklistPosition(checklists: List<Checklist>): Long =
        (checklists.maxOfOrNull { it.position } ?: -1L) + 1L

    fun orderedChecklists(checklists: List<Checklist>): List<Checklist> =
        checklists.sortedWith(compareBy<Checklist> { it.position }.thenBy { it.createdAt })

    /** Checklists whose title or one of whose items contains [query] (case and accent insensitive). */
    fun search(checklists: List<Checklist>, query: String): List<Pair<Checklist, List<ChecklistItem>>> {
        val q = normalize(query.trim())
        if (q.isEmpty()) return orderedChecklists(checklists).map { it to emptyList() }
        return orderedChecklists(checklists).mapNotNull { c ->
            val items = c.items.filter { normalize(it.text).contains(q) }
            if (normalize(c.title).contains(q) || items.isNotEmpty()) c to items else null
        }
    }

    fun normalize(s: String): String =
        java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .lowercase(Locale.ROOT)

    /** Plain-text rendering used by the "Share as text" action. */
    fun toPlainText(checklist: Checklist, locale: Locale = Locale.getDefault()): String {
        val s = sections(checklist, locale)
        return buildString {
            append(listOfNotNull(checklist.emoji, checklist.title).joinToString(" "))
            append('\n')
            s.todo.forEach { append("☐ ").append(it.text).append('\n') }
            s.checked.forEach { append("☑ ").append(it.text).append('\n') }
        }.trimEnd()
    }

    /**
     * Next trigger of a reminder strictly after [now], or null when a one-time reminder has passed.
     * Repetitions follow the calendar of [zone], so the wall-clock time survives daylight saving changes.
     */
    fun nextReminder(reminder: Reminder, now: Long, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): Reminder? {
        if (reminder.at > now) return reminder
        val days = when (reminder.repeat) {
            ReminderRepeat.NONE -> return null
            ReminderRepeat.DAILY -> 1L
            ReminderRepeat.WEEKLY -> 7L
        }
        var t = java.time.Instant.ofEpochMilli(reminder.at).atZone(zone)
        while (t.toInstant().toEpochMilli() <= now) t = t.plusDays(days)
        return reminder.copy(at = t.toInstant().toEpochMilli())
    }
}
