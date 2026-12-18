package io.github.korrozyf.mychecklists.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.korrozyf.mychecklists.R
import io.github.korrozyf.mychecklists.data.ChecklistLogic
import io.github.korrozyf.mychecklists.data.Reminder
import io.github.korrozyf.mychecklists.data.ReminderRepeat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** Dialog to create a checklist or edit its name, emoji and colour. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChecklistDetailsDialog(
    titleRes: Int,
    initialTitle: String,
    initialEmoji: String?,
    initialColor: String?,
    dark: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (title: String, emoji: String?, color: String?) -> Unit,
) {
    var title by remember { mutableStateOf(TextFieldValue(initialTitle, TextRange(initialTitle.length))) }
    var emoji by rememberSaveable { mutableStateOf(initialEmoji) }
    var color by rememberSaveable { mutableStateOf(initialColor) }
    val focus = remember { FocusRequester() }
    val valid = title.text.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(titleRes)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.checklist_name)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = {
                        if (valid) onConfirm(title.text, emoji, color)
                    }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("checklistNameField"),
                )
                AutoFocus(focus)
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.icon), style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ChoiceBox(selected = emoji == null, onClick = { emoji = null }, description = stringResource(R.string.none)) {
                        Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                    Palette.emojis.forEach { e ->
                        ChoiceBox(selected = emoji == e, onClick = { emoji = e }, description = e) {
                            Text(e, fontSize = 20.sp)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.color), style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ColorDot(null, color == null, dark, stringResource(R.string.none)) { color = null }
                    Palette.entries.forEach { entry ->
                        ColorDot(entry.key, color == entry.key, dark, entry.key) { color = entry.key }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(title.text, emoji, color) }, enabled = valid, modifier = Modifier.testTag("confirmDetails")) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun ChoiceBox(selected: Boolean, onClick: () -> Unit, description: String, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(40.dp)
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
            .border(if (selected) 2.dp else 0.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface, shape)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton),
    ) { content() }
}

@Composable
private fun ColorDot(key: String?, selected: Boolean, dark: Boolean, description: String, onClick: () -> Unit) {
    val c = Palette.color(key, dark) ?: MaterialTheme.colorScheme.surfaceVariant
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(c)
            .border(2.dp, if (selected) MaterialTheme.colorScheme.onSurface else c, CircleShape)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton),
    ) {
        if (selected) Icon(Icons.Filled.Check, contentDescription = description, tint = MaterialTheme.colorScheme.onSurface)
        else if (key == null) Icon(Icons.Filled.Block, contentDescription = description, modifier = Modifier.size(18.dp))
    }
}

@Composable
fun EditItemDialog(initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit, onDelete: () -> Unit) {
    var text by remember { mutableStateOf(TextFieldValue(initial, TextRange(initial.length))) }
    val focus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.edit_item)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = {
                    if (text.text.isNotBlank()) onSave(text.text)
                }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("editItemField"),
            )
            AutoFocus(focus)
        },
        confirmButton = {
            TextButton(onClick = { onSave(text.text) }, enabled = text.text.isNotBlank()) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDelete) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    destructive: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("confirmButton")) {
                Text(confirmLabel, color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

fun formatDateTime(epochMillis: Long, locale: Locale): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withLocale(locale)
        .format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))

@Composable
fun repeatLabel(repeat: ReminderRepeat): String = stringResource(
    when (repeat) {
        ReminderRepeat.NONE -> R.string.repeat_none
        ReminderRepeat.DAILY -> R.string.repeat_daily
        ReminderRepeat.WEEKLY -> R.string.repeat_weekly
    },
)

/** Reminder editor: date, time and repetition. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderDialog(
    current: Reminder?,
    onDismiss: () -> Unit,
    onSave: (Reminder) -> Unit,
    onRemove: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val zone = ZoneId.systemDefault()
    val initial = current?.let { LocalDateTime.ofInstant(Instant.ofEpochMilli(it.at), zone) }
        ?: LocalDateTime.now(zone).plusHours(1).withMinute(0).withSecond(0).withNano(0)
    var date by rememberSaveable { mutableLongStateOf(initial.toLocalDate().toEpochDay()) }
    var hour by rememberSaveable { mutableIntStateOf(initial.hour) }
    var minute by rememberSaveable { mutableIntStateOf(initial.minute) }
    var repeat by rememberSaveable { mutableStateOf(current?.repeat ?: ReminderRepeat.NONE) }
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }

    val at = LocalDateTime.of(LocalDate.ofEpochDay(date), LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli()
    val effective = ChecklistLogic.nextReminder(Reminder(at, repeat), System.currentTimeMillis())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reminder)) },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pickDate = true }) {
                        Text(LocalDate.ofEpochDay(date).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)))
                    }
                    OutlinedButton(onClick = { pickTime = true }) {
                        Text(LocalTime.of(hour, minute).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)))
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.repeat), style = MaterialTheme.typography.labelLarge)
                ReminderRepeat.entries.forEach { r ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().selectable(selected = repeat == r, onClick = { repeat = r }, role = Role.RadioButton),
                    ) {
                        RadioButton(selected = repeat == r, onClick = null, modifier = Modifier.padding(8.dp))
                        Text(repeatLabel(r))
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (effective == null) {
                    Text(stringResource(R.string.reminder_in_past), color = MaterialTheme.colorScheme.error)
                } else {
                    Text(stringResource(R.string.reminder_next, formatDateTime(effective.at, locale)), style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { effective?.let(onSave) }, enabled = effective != null) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            Row {
                if (current != null) TextButton(onClick = onRemove) { Text(stringResource(R.string.remove), color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
    )

    if (pickDate) {
        // The Material date picker works with UTC midnight timestamps.
        val state = rememberDatePickerState(initialSelectedDateMillis = LocalDate.ofEpochDay(date).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { date = Math.floorDiv(it, 86_400_000L) }
                    pickDate = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(state = state) }
    }
    if (pickTime) {
        val state = rememberTimePickerState(initialHour = hour, initialMinute = minute, is24Hour = !locale.language.equals("en"))
        AlertDialog(
            onDismissRequest = { pickTime = false },
            text = { TimeInput(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    hour = state.hour
                    minute = state.minute
                    pickTime = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** Requests focus once the target is attached. Dialogs compose their content in a separate window. */
@Composable
fun AutoFocus(requester: FocusRequester) {
    LaunchedEffect(requester) {
        kotlinx.coroutines.delay(100)
        runCatching { requester.requestFocus() }
    }
}
