package io.github.korrozyf.mychecklists.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** How the items of a checklist are ordered inside each section (to do / checked). */
@Serializable
enum class SortMode {
    @SerialName("creation") CREATION,
    @SerialName("alphabetical") ALPHABETICAL,
    @SerialName("manual") MANUAL,
}

@Serializable
enum class ReminderRepeat {
    @SerialName("none") NONE,
    @SerialName("daily") DAILY,
    @SerialName("weekly") WEEKLY,
}

@Serializable
data class Reminder(
    /** Epoch milliseconds of the next trigger. */
    val at: Long,
    val repeat: ReminderRepeat = ReminderRepeat.NONE,
)

@Serializable
data class ChecklistItem(
    val id: String,
    val text: String,
    val checked: Boolean = false,
    val createdAt: Long,
    /** Manual order. Values are unique inside a checklist; only their relative order matters. */
    val position: Long,
    val checkedAt: Long? = null,
)

@Serializable
data class Checklist(
    val id: String,
    val title: String,
    val emoji: String? = null,
    /** Key of a colour in the app palette, see ui/Palette.kt. */
    val color: String? = null,
    val createdAt: Long,
    val updatedAt: Long = createdAt,
    /** Order of the checklist on the home screen. */
    val position: Long,
    val sortMode: SortMode = SortMode.CREATION,
    val checkedCollapsed: Boolean = false,
    val reminder: Reminder? = null,
    val items: List<ChecklistItem> = emptyList(),
) {
    val checkedCount: Int get() = items.count { it.checked }
    val totalCount: Int get() = items.size
    val remainingCount: Int get() = totalCount - checkedCount
}

@Serializable
data class AppData(
    val checklists: List<Checklist> = emptyList(),
)

/** Envelope written to backup and export files. */
@Serializable
data class ExportFile(
    val app: String = APP_ID,
    val formatVersion: Int = FORMAT_VERSION,
    val exportedAt: Long,
    val checklists: List<Checklist>,
) {
    companion object {
        const val APP_ID = "mychecklists"
        const val FORMAT_VERSION = 1
    }
}
