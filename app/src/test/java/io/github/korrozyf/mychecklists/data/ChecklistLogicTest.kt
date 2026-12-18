package io.github.korrozyf.mychecklists.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

class ChecklistLogicTest {
    private val fr = Locale.FRENCH

    private fun checklist(vararg texts: String, mode: SortMode = SortMode.CREATION): Checklist {
        var c = Checklist(id = "c", title = "Test", createdAt = 0, position = 0, sortMode = mode)
        texts.forEachIndexed { i, t -> c = ChecklistLogic.addItem(c, t, now = 1000L + i, id = "i$i") }
        return c
    }

    private fun texts(items: List<ChecklistItem>) = items.map { it.text }

    @Test
    fun `items are trimmed and blank items ignored`() {
        val c = checklist("  Milk  ", "   ")
        assertEquals(listOf("Milk"), texts(c.items))
    }

    @Test
    fun `creation order keeps the order in which items were added`() {
        val c = checklist("pear", "Apple", "banana")
        assertEquals(listOf("pear", "Apple", "banana"), texts(ChecklistLogic.sections(c, fr).todo))
    }

    @Test
    fun `alphabetical order ignores case and accents`() {
        val c = checklist("Pomme", "éclair", "banane", "Ail", "eau", mode = SortMode.ALPHABETICAL)
        assertEquals(listOf("Ail", "banane", "eau", "éclair", "Pomme"), texts(ChecklistLogic.sections(c, fr).todo))
    }

    @Test
    fun `unchecked items are in the top section and checked items in the bottom section`() {
        var c = checklist("a", "b", "c", "d")
        c = ChecklistLogic.setChecked(c, "i1", true, 2000)
        c = ChecklistLogic.setChecked(c, "i3", true, 2001)
        val s = ChecklistLogic.sections(c, fr)
        assertEquals(listOf("a", "c"), texts(s.todo))
        assertEquals(listOf("b", "d"), texts(s.checked))
        assertTrue(s.checked.all { it.checked && it.checkedAt != null })
    }

    @Test
    fun `unchecking an item moves it back to the top section at its sorted place`() {
        var c = checklist("c", "a", "b", mode = SortMode.ALPHABETICAL)
        c = ChecklistLogic.setChecked(c, "i1", true, 2000)
        assertEquals(listOf("b", "c"), texts(ChecklistLogic.sections(c, fr).todo))
        c = ChecklistLogic.setChecked(c, "i1", false, 2001)
        assertEquals(listOf("a", "b", "c"), texts(ChecklistLogic.sections(c, fr).todo))
        assertNull(c.items.first { it.id == "i1" }.checkedAt)
    }

    @Test
    fun `sort mode applies to the checked section too`() {
        var c = checklist("z", "y", "x", mode = SortMode.ALPHABETICAL)
        c.items.forEach { c = ChecklistLogic.setChecked(c, it.id, true, 3000) }
        assertEquals(listOf("x", "y", "z"), texts(ChecklistLogic.sections(c, fr).checked))
    }

    @Test
    fun `manual order follows the displayed order and survives check changes`() {
        var c = checklist("a", "b", "c")
        c = ChecklistLogic.applyManualOrder(c, listOf("i2", "i0", "i1"), 5000)
        assertEquals(SortMode.MANUAL, c.sortMode)
        assertEquals(listOf("c", "a", "b"), texts(ChecklistLogic.sections(c, fr).todo))
        c = ChecklistLogic.setChecked(c, "i0", true, 5001)
        c = ChecklistLogic.setChecked(c, "i0", false, 5002)
        assertEquals(listOf("c", "a", "b"), texts(ChecklistLogic.sections(c, fr).todo))
        val withNew = ChecklistLogic.addItem(c, "d", 6000, "i3")
        assertEquals(listOf("c", "a", "b", "d"), texts(ChecklistLogic.sections(withNew, fr).todo))
        assertEquals(4, withNew.items.map { it.position }.toSet().size)
    }

    @Test
    fun `uncheck all and remove checked`() {
        var c = checklist("a", "b", "c")
        c = ChecklistLogic.setChecked(c, "i0", true, 1)
        c = ChecklistLogic.setChecked(c, "i2", true, 1)
        assertEquals(listOf("b"), texts(ChecklistLogic.removeChecked(c, 2).items))
        assertTrue(ChecklistLogic.uncheckAll(c, 2).items.none { it.checked })
    }

    @Test
    fun `duplicate creates an unchecked copy with new identifiers`() {
        var c = checklist("a", "b").copy(reminder = Reminder(99))
        c = ChecklistLogic.setChecked(c, "i0", true, 1)
        val copy = ChecklistLogic.duplicate(c, "Test (copy)", 10, 1)
        assertEquals("Test (copy)", copy.title)
        assertTrue(copy.items.none { it.checked })
        assertTrue(copy.items.none { it.id in setOf("i0", "i1") })
        assertTrue(copy.id != c.id)
        assertNull(copy.reminder)
    }

    @Test
    fun `move element in list`() {
        assertEquals(listOf(2, 1, 3), ChecklistLogic.move(listOf(1, 2, 3), 1, 0))
        assertEquals(listOf(2, 3, 1), ChecklistLogic.move(listOf(1, 2, 3), 0, 2))
        assertEquals(listOf(1, 2, 3), ChecklistLogic.move(listOf(1, 2, 3), 0, 5))
    }

    @Test
    fun `search matches titles and items without case or accents`() {
        val a = checklist("Crème fraîche", "Pain").copy(id = "a", title = "Courses", position = 0)
        val b = Checklist(id = "b", title = "Vacances été", createdAt = 0, position = 1)
        assertEquals(listOf("a"), ChecklistLogic.search(listOf(a, b), "CREME").map { it.first.id })
        assertEquals(listOf("Crème fraîche"), texts(ChecklistLogic.search(listOf(a, b), "creme").first().second))
        assertEquals(listOf("b"), ChecklistLogic.search(listOf(a, b), "ete").map { it.first.id })
        assertTrue(ChecklistLogic.search(listOf(a, b), "zzz").isEmpty())
    }

    @Test
    fun `plain text lists to-do items first`() {
        var c = checklist("a", "b").copy(emoji = "🛒", title = "Shop")
        c = ChecklistLogic.setChecked(c, "i0", true, 1)
        assertEquals("🛒 Shop\n☐ b\n☑ a", ChecklistLogic.toPlainText(c, fr))
    }

    @Test
    fun `one-time reminder in the past is dropped, repeating reminders move forward on the calendar`() {
        val zone = ZoneId.of("Europe/Paris")
        // 29 March 2026: switch to summer time in Paris. A daily 9:00 reminder must stay at 9:00.
        val at = LocalDateTime.of(2026, 3, 28, 9, 0).atZone(zone).toInstant().toEpochMilli()
        val now = LocalDateTime.of(2026, 3, 29, 12, 0).atZone(zone).toInstant().toEpochMilli()
        assertNull(ChecklistLogic.nextReminder(Reminder(at, ReminderRepeat.NONE), now, zone))
        val next = ChecklistLogic.nextReminder(Reminder(at, ReminderRepeat.DAILY), now, zone)!!
        assertEquals(LocalDateTime.of(2026, 3, 30, 9, 0), LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(next.at), zone))
        val weekly = ChecklistLogic.nextReminder(Reminder(at, ReminderRepeat.WEEKLY), now, zone)!!
        assertEquals(LocalDateTime.of(2026, 4, 4, 9, 0), LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(weekly.at), zone))
        val future = Reminder(now + 1000)
        assertEquals(future, ChecklistLogic.nextReminder(future, now, zone))
    }

    @Test
    fun `import gets new identifiers and positions after existing checklists`() {
        val src = checklist("a").copy(id = "x", position = 0, title = "  ")
        val out = ChecklistLogic.prepareImport(listOf(src), firstPosition = 5, now = 10)
        assertEquals(5L, out[0].position)
        assertTrue(out[0].id != "x")
        assertEquals("Checklist", out[0].title)
        assertTrue(out[0].items[0].id != "i0")
    }
}
