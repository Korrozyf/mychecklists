package io.github.korrozyf.mychecklists.data

import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class BackupFormatTest {
    private val sample = Checklist(
        id = "c1",
        title = "Groceries",
        emoji = "🛒",
        color = "green",
        createdAt = 1,
        position = 0,
        sortMode = SortMode.ALPHABETICAL,
        reminder = Reminder(123, ReminderRepeat.WEEKLY),
        items = listOf(ChecklistItem("i1", "Milk", checked = true, createdAt = 2, position = 0, checkedAt = 3)),
    )

    @Test
    fun `round trip keeps every field`() {
        val text = BackupFormat.encode(listOf(sample), now = 42)
        assertEquals(listOf(sample), BackupFormat.decode(text))
    }

    @Test
    fun `unknown fields are ignored for forward compatibility within the same format`() {
        val text = """{"app":"mychecklists","formatVersion":1,"exportedAt":0,"future":true,
            "checklists":[{"id":"a","title":"T","createdAt":0,"position":0,"newField":1,"sortMode":"weird"}]}"""
        val list = BackupFormat.decode(text)
        assertEquals("T", list[0].title)
        assertEquals(SortMode.CREATION, list[0].sortMode)
    }

    private fun expect(reason: ImportException.Reason, text: String) {
        try {
            BackupFormat.decode(text)
            fail("Expected $reason")
        } catch (e: ImportException) {
            assertEquals(reason, e.reason)
        }
    }

    @Test
    fun `foreign, newer and broken files are rejected`() {
        expect(ImportException.Reason.NOT_A_CHECKLIST_FILE, "not json")
        expect(ImportException.Reason.NOT_A_CHECKLIST_FILE, """{"app":"other","formatVersion":1}""")
        expect(ImportException.Reason.NEWER_FORMAT, """{"app":"mychecklists","formatVersion":99,"checklists":[]}""")
        expect(ImportException.Reason.INVALID_CONTENT, """{"app":"mychecklists","formatVersion":1,"exportedAt":0,"checklists":[{"title":"no id"}]}""")
    }
}
