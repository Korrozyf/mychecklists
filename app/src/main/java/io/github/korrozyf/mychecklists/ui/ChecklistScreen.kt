package io.github.korrozyf.mychecklists.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.RemoveDone
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import io.github.korrozyf.mychecklists.R
import io.github.korrozyf.mychecklists.data.Checklist
import io.github.korrozyf.mychecklists.data.ChecklistItem
import io.github.korrozyf.mychecklists.data.ChecklistLogic
import io.github.korrozyf.mychecklists.data.ChecklistRepository
import io.github.korrozyf.mychecklists.data.SortMode
import io.github.korrozyf.mychecklists.util.Sharing
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableCollectionItemScope
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChecklistScreen(
    checklist: Checklist,
    repo: ChecklistRepository,
    dark: Boolean,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val locale = LocalConfiguration.current.locales[0]
    val id = checklist.id
    val manual = checklist.sortMode == SortMode.MANUAL

    var sortMenu by remember { mutableStateOf(false) }
    var moreMenu by remember { mutableStateOf(false) }
    var editDetails by rememberSaveable { mutableStateOf(false) }
    var editReminder by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var confirmRemoveChecked by rememberSaveable { mutableStateOf(false) }
    var editingItemId by rememberSaveable { mutableStateOf<String?>(null) }

    val sections = remember(checklist, locale) { ChecklistLogic.sections(checklist, locale) }
    var todo by remember(sections) { mutableStateOf(sections.todo) }
    var checked by remember(sections) { mutableStateOf(sections.checked) }

    val deletedMsg = stringResource(R.string.item_deleted)
    val undoLabel = stringResource(R.string.undo)
    val notifDisabledMsg = stringResource(R.string.notifications_disabled)
    val copyFormat = stringResource(R.string.copy_title_format)

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) scope.launch { snackbar.showSnackbar(notifDisabledMsg, duration = SnackbarDuration.Long) }
    }

    fun deleteItem(item: ChecklistItem) {
        val removed = repo.deleteItem(id, item.id) ?: return
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val r = snackbar.showSnackbar(deletedMsg, actionLabel = undoLabel, duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) repo.restoreItem(id, removed)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { editDetails = true }.testTag("checklistTitle"),
                    ) {
                        Text(
                            listOfNotNull(checklist.emoji, checklist.title).joinToString(" "),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { sortMenu = true }, modifier = Modifier.testTag("sortButton")) {
                            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = stringResource(R.string.sort))
                        }
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            SortMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(sortLabel(mode))) },
                                    leadingIcon = {
                                        if (mode == checklist.sortMode) Icon(Icons.Filled.Check, contentDescription = null)
                                        else Spacer(Modifier.width(24.dp))
                                    },
                                    onClick = {
                                        sortMenu = false
                                        if (mode == SortMode.MANUAL) {
                                            // Start the manual order from what is currently displayed.
                                            repo.applyManualOrder(id, todo.map { it.id } + checked.map { it.id })
                                        } else {
                                            repo.setSortMode(id, mode)
                                        }
                                    },
                                    modifier = Modifier.testTag("sort_${mode.name}"),
                                )
                            }
                        }
                    }
                    Box {
                        IconButton(onClick = { moreMenu = true }, modifier = Modifier.testTag("moreButton")) {
                            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more_options))
                        }
                        DropdownMenu(expanded = moreMenu, onDismissRequest = { moreMenu = false }) {
                            MenuEntry(Icons.Filled.Edit, R.string.edit_checklist) { moreMenu = false; editDetails = true }
                            MenuEntry(Icons.Filled.Notifications, R.string.reminder) { moreMenu = false; editReminder = true }
                            MenuEntry(Icons.Filled.Share, R.string.share_as_text) {
                                moreMenu = false
                                Sharing.shareText(context, checklist.title, ChecklistLogic.toPlainText(checklist, locale))
                            }
                            MenuEntry(Icons.Filled.FileUpload, R.string.export_file) {
                                moreMenu = false
                                Sharing.shareJsonFile(context, Sharing.safeFileName(checklist.title), repo.exportJson(listOf(id)))
                            }
                            MenuEntry(Icons.Filled.ContentCopy, R.string.duplicate) {
                                moreMenu = false
                                repo.duplicateChecklist(id, String.format(copyFormat, checklist.title))?.let(onOpen)
                            }
                            MenuEntry(Icons.Filled.RemoveDone, R.string.uncheck_all) { moreMenu = false; repo.uncheckAll(id) }
                            MenuEntry(Icons.Filled.DeleteSweep, R.string.remove_checked) { moreMenu = false; confirmRemoveChecked = true }
                            MenuEntry(Icons.Filled.Delete, R.string.delete_checklist_title) { moreMenu = false; confirmDelete = true }
                        }
                    }
                },
            )
        },
        bottomBar = { AddItemBar(onAdd = { repo.addItem(id, it) }) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val listState = rememberLazyListState()
        val reorderState = rememberReorderableLazyListState(listState) { from, to ->
            val fromKey = from.key as? String
            val toKey = to.key as? String
            val a = todo.indexOfFirst { it.id == fromKey }
            val b = todo.indexOfFirst { it.id == toKey }
            if (a >= 0 && b >= 0) {
                todo = ChecklistLogic.move(todo, a, b)
            } else {
                val c = checked.indexOfFirst { it.id == fromKey }
                val d = checked.indexOfFirst { it.id == toKey }
                if (c >= 0 && d >= 0) checked = ChecklistLogic.move(checked, c, d)
            }
        }
        val saveOrder: () -> Unit = { repo.applyManualOrder(id, todo.map { it.id } + checked.map { it.id }) }

        LazyColumn(
            state = listState,
            contentPadding = padding,
            modifier = Modifier.fillMaxSize().testTag("itemList"),
        ) {
            if (checklist.items.isEmpty()) {
                item(key = "empty") {
                    Text(
                        stringResource(R.string.empty_checklist),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            } else {
                item(key = "header_todo") {
                    SectionHeader(stringResource(R.string.section_todo, todo.size), Modifier.testTag("headerTodo"))
                }
                if (todo.isEmpty()) {
                    item(key = "all_done") {
                        Text(
                            stringResource(R.string.all_done),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                        )
                    }
                }
                items(todo, key = { it.id }) { item ->
                    ReorderableItem(reorderState, key = item.id) { dragging ->
                        ItemRow(
                            item = item,
                            manual = manual,
                            dragging = dragging,
                            onToggle = { repo.setChecked(id, item.id, !item.checked) },
                            onEdit = { editingItemId = item.id },
                            onDelete = { deleteItem(item) },
                            onDragStopped = saveOrder,
                        )
                    }
                }
                if (checked.isNotEmpty()) {
                    item(key = "header_checked") {
                        CheckedHeader(
                            count = checked.size,
                            collapsed = checklist.checkedCollapsed,
                            onToggleCollapsed = { repo.setCheckedCollapsed(id, !checklist.checkedCollapsed) },
                            onUncheckAll = { repo.uncheckAll(id) },
                        )
                    }
                    if (!checklist.checkedCollapsed) {
                        items(checked, key = { it.id }) { item ->
                            ReorderableItem(reorderState, key = item.id) { dragging ->
                                ItemRow(
                                    item = item,
                                    manual = manual,
                                    dragging = dragging,
                                    onToggle = { repo.setChecked(id, item.id, !item.checked) },
                                    onEdit = { editingItemId = item.id },
                                    onDelete = { deleteItem(item) },
                                    onDragStopped = saveOrder,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (editDetails) {
        ChecklistDetailsDialog(
            titleRes = R.string.edit_checklist,
            initialTitle = checklist.title,
            initialEmoji = checklist.emoji,
            initialColor = checklist.color,
            dark = dark,
            onDismiss = { editDetails = false },
            onConfirm = { title, emoji, color ->
                repo.updateChecklistDetails(id, title, emoji, color)
                editDetails = false
            },
        )
    }
    if (editReminder) {
        ReminderDialog(
            current = checklist.reminder,
            onDismiss = { editReminder = false },
            onSave = { reminder ->
                repo.setReminder(id, reminder)
                editReminder = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onRemove = {
                repo.setReminder(id, null)
                editReminder = false
            },
        )
    }
    val editingItem = editingItemId?.let { itemId -> checklist.items.find { it.id == itemId } }
    if (editingItem != null) {
        val item = editingItem
        val itemId = editingItem.id
        EditItemDialog(
            initial = item.text,
            onDismiss = { editingItemId = null },
            onSave = { text ->
                repo.editItem(id, itemId, text)
                editingItemId = null
            },
            onDelete = {
                editingItemId = null
                deleteItem(item)
            },
        )
    }
    if (confirmRemoveChecked) {
        ConfirmDialog(
            title = stringResource(R.string.remove_checked),
            message = stringResource(R.string.remove_checked_message, checklist.checkedCount),
            confirmLabel = stringResource(R.string.delete),
            onDismiss = { confirmRemoveChecked = false },
            onConfirm = {
                repo.removeChecked(id)
                confirmRemoveChecked = false
            },
        )
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.delete_checklist_title),
            message = stringResource(R.string.delete_checklist_message, checklist.title),
            confirmLabel = stringResource(R.string.delete),
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                onBack()
                repo.deleteChecklist(id)
            },
        )
    }
}

fun sortLabel(mode: SortMode): Int = when (mode) {
    SortMode.CREATION -> R.string.sort_creation
    SortMode.ALPHABETICAL -> R.string.sort_alphabetical
    SortMode.MANUAL -> R.string.sort_manual
}

@Composable
private fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun CheckedHeader(count: Int, collapsed: Boolean, onToggleCollapsed: () -> Unit, onUncheckAll: () -> Unit) {
    Column {
        HorizontalDivider(Modifier.padding(top = 8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleCollapsed)
                .padding(start = 8.dp, end = 8.dp)
                .testTag("headerChecked"),
        ) {
            Icon(
                if (collapsed) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
                contentDescription = stringResource(if (collapsed) R.string.expand else R.string.collapse),
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                stringResource(R.string.section_checked, count),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f).padding(8.dp),
            )
            TextButton(onClick = onUncheckAll, modifier = Modifier.testTag("uncheckAll")) {
                Text(stringResource(R.string.uncheck_all))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun ReorderableCollectionItemScope.ItemRow(
    item: ChecklistItem,
    manual: Boolean,
    dragging: Boolean,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDragStopped: () -> Unit,
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value != SwipeToDismissBoxValue.Settled) {
                onDelete()
                true
            } else {
                false
            }
        },
    )
    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            val color by animateColorAsState(
                if (dismissState.targetValue == SwipeToDismissBoxValue.Settled) Color.Transparent else MaterialTheme.colorScheme.errorContainer,
                label = "swipe",
            )
            Box(
                contentAlignment = if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) Alignment.CenterEnd else Alignment.CenterStart,
                modifier = Modifier.fillMaxSize().background(color).padding(horizontal = 24.dp),
            ) {
                Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
            }
        },
    ) {
        Surface(
            tonalElevation = if (dragging) 6.dp else 0.dp,
            shadowElevation = if (dragging) 6.dp else 0.dp,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(onClick = onToggle, onLongClick = onEdit)
                    .padding(start = 4.dp, end = 4.dp)
                    .testTag("item_${item.text}")
            ) {
                Checkbox(checked = item.checked, onCheckedChange = { onToggle() })
                Text(
                    item.text,
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = if (item.checked) TextDecoration.LineThrough else null,
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 12.dp)
                        .alpha(if (item.checked) 0.6f else 1f),
                )
                if (manual) {
                    IconButton(onClick = {}, modifier = Modifier.draggableHandle(onDragStopped = onDragStopped)) {
                        Icon(Icons.Filled.DragHandle, contentDescription = stringResource(R.string.reorder))
                    }
                }
            }
        }
    }
}

/** Quick entry field: after pressing Enter the field stays focused for the next item. */
@Composable
private fun AddItemBar(onAdd: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val submit = {
        if (text.isNotBlank()) {
            onAdd(text)
            text = ""
        }
        focus.requestFocus()
    }
    Surface(
        tonalElevation = 3.dp,
        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(stringResource(R.string.add_item_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.weight(1f).focusRequester(focus).testTag("addItemField"),
            )
            IconButton(onClick = { submit() }, enabled = text.isNotBlank(), modifier = Modifier.testTag("addItemButton")) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.add_item))
            }
        }
    }
}
