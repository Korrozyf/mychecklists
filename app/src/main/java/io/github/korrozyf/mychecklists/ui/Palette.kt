package io.github.korrozyf.mychecklists.ui

import androidx.compose.ui.graphics.Color

/** Colours a checklist can be tagged with. Keys are stored, so never rename them. */
object Palette {
    data class Entry(val key: String, val light: Color, val dark: Color)

    val entries = listOf(
        Entry("red", Color(0xFFE57373), Color(0xFFEF9A9A)),
        Entry("orange", Color(0xFFFFB74D), Color(0xFFFFCC80)),
        Entry("yellow", Color(0xFFFDD835), Color(0xFFFFF176)),
        Entry("green", Color(0xFF66BB6A), Color(0xFFA5D6A7)),
        Entry("teal", Color(0xFF26A69A), Color(0xFF80CBC4)),
        Entry("blue", Color(0xFF42A5F5), Color(0xFF90CAF9)),
        Entry("purple", Color(0xFFAB47BC), Color(0xFFCE93D8)),
        Entry("pink", Color(0xFFEC407A), Color(0xFFF48FB1)),
        Entry("grey", Color(0xFF90A4AE), Color(0xFFB0BEC5)),
    )

    fun color(key: String?, dark: Boolean): Color? =
        entries.find { it.key == key }?.let { if (dark) it.dark else it.light }

    val emojis = listOf(
        "📋", "✅", "🛒", "🧳", "🏠", "🍳", "🎁", "🔧", "💼", "📚",
        "🏋️", "🌱", "🐾", "✈️", "🎉", "💊", "🚗", "👶", "🎒", "⭐",
    )
}
