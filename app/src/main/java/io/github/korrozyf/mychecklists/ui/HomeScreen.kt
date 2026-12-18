package io.github.korrozyf.mychecklists.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.korrozyf.mychecklists.R
import io.github.korrozyf.mychecklists.data.Checklist
import io.github.korrozyf.mychecklists.data.ChecklistItem
import io.github.korrozyf.mychecklists.data.ChecklistLogic
import io.github.korrozyf.mychecklists.data.ChecklistRepository
import io.github.korrozyf.mychecklists.util.Sharing
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    repo: ChecklistRepository,
    dark: Boolean,
    snackbar: SnackbarHostState,
    onOpen: (String) -> Unit,
    onSettings: () -> Unit,
) {
    val data by repo.data.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var creating by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<String?>(null) }
    val copyFormat = stringResource(R.string.copy_title_format)

    BackHandler(enabled = searching) { searching = false; query = "" }

    Scaffold(
        topBar = {
            if (searching) {
                val focus = remember { FocusRequester() }
                LaunchedEffect(Unit) { focus.requestFocus() }
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = { searching = false; query = "" }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    },
                    title = {
                        TextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text(stringResource(R.string.search_hint)) },
                            singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                            ),
                            modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("searchField"),
                        )
                    },
                    actions = {
                        if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.clear))
                        }
                    },
                )
            } else {
                TopAppBar(
                    title = { Text(stringResource(R.string.app_name)) },
                    actions = {
                        IconButton(onClick = { searching = true }) {
                            Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.search))
                        }
                        IconButton(onClick = onSettings) {
                            Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings))
                        }
                    },
                )
            }
        },
        floatingActionButton = {
            if (!searching) {
                ExtendedFloatingActionButton(
                    onClick = { creating = true },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.new_checklist)) },
                    modifier = Modifier.testTag("newChecklist"),
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val actions = ChecklistActions(
            onEdit = { editingId = it.id },
            onDuplicate = { c -> repo.duplicateChecklist(c.id, String.format(copyFormat, c.title)) },
            onShareText = { c -> Sharing.shareText(context, c.title, ChecklistLogic.toPlainText(c)) },
            onExport = { c -> Sharing.shareJsonFile(context, Sharing.safeFileName(c.title), repo.exportJson(listOf(c.id))) },
            onDelete = { deletingId = it.id },
        )
        when {
            data.checklists.isEmpty() -> EmptyHome(Modifier.padding(padding))
            searching && query.isNotBlank() -> SearchResults(
                results = ChecklistLogic.search(data.checklists, query),
                dark = dark,
                padding = padding,
                onOpen = onOpen,
                actions = actions,
            )
            else -> ReorderableHome(
                checklists = ChecklistLogic.orderedChecklists(data.checklists),
                dark = dark,
                padding = padding,
                onOpen = onOpen,
                onReorder = { repo.reorderChecklists(it) },
                actions = actions,
            )
        }
    }

    if (creating) {
        ChecklistDetailsDialog(
            titleRes = R.string.new_checklist,
            initialTitle = "",
            initialEmoji = null,
            initialColor = null,
            dark = dark,
            onDismiss = { creating = false },
            onConfirm = { title, emoji, color ->
                creating = false
                onOpen(repo.createChecklist(title, emoji, color))
            },
        )
    }
    val editing = editingId?.let { id -> data.checklists.find { it.id == id } }
    if (editing != null) {
        val c = editing
        val id = editing.id
        ChecklistDetailsDialog(
            titleRes = R.string.edit_checklist,
            initialTitle = c.title,
            initialEmoji = c.emoji,
            initialColor = c.color,
            dark = dark,
            onDismiss = { editingId = null },
            onConfirm = { title, emoji, color ->
                repo.updateChecklistDetails(id, title, emoji, color)
                editingId = null
            },
        )
    }
    val deleting = deletingId?.let { id -> data.checklists.find { it.id == id } }
    if (deleting != null) {
        val c = deleting
        val id = deleting.id
        ConfirmDialog(
            title = stringResource(R.string.delete_checklist_title),
            message = stringResource(R.string.delete_checklist_message, c.title),
            confirmLabel = stringResource(R.string.delete),
            onDismiss = { deletingId = null },
            onConfirm = {
                repo.deleteChecklist(id)
                deletingId = null
            },
        )
    }
}

data class ChecklistActions(
    val onEdit: (Checklist) -> Unit,
    val onDuplicate: (Checklist) -> Unit,
    val onShareText: (Checklist) -> Unit,
    val onExport: (Checklist) -> Unit,
    val onDelete: (Checklist) -> Unit,
)

@Composable
private fun EmptyHome(modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.Outlined.CheckCircle,
            contentDescription = null,
            modifier = Modifier.size(72.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.empty_home_title), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.empty_home_message),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ReorderableHome(
    checklists: List<Checklist>,
    dark: Boolean,
    padding: PaddingValues,
    onOpen: (String) -> Unit,
    onReorder: (List<String>) -> Unit,
    actions: ChecklistActions,
) {
    var list by remember(checklists) { mutableStateOf(checklists) }
    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        list = ChecklistLogic.move(list, from.index, to.index)
    }
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(
            start = 12.dp,
            end = 12.dp,
            top = padding.calculateTopPadding() + 4.dp,
            bottom = padding.calculateBottomPadding() + 96.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize().testTag("checklistList"),
    ) {
        items(list, key = { it.id }) { c ->
            ReorderableItem(reorderState, key = c.id) { isDragging ->
                ChecklistCard(
                    checklist = c,
                    dark = dark,
                    elevated = isDragging,
                    onClick = { onOpen(c.id) },
                    actions = actions,
                    dragHandle = {
                        IconButton(
                            onClick = {},
                            modifier = Modifier.draggableHandle(onDragStopped = { onReorder(list.map { it.id }) }),
                        ) {
                            Icon(Icons.Filled.DragHandle, contentDescription = stringResource(R.string.reorder))
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun SearchResults(
    results: List<Pair<Checklist, List<ChecklistItem>>>,
    dark: Boolean,
    padding: PaddingValues,
    onOpen: (String) -> Unit,
    actions: ChecklistActions,
) {
    if (results.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(padding).padding(32.dp), contentAlignment = Alignment.TopCenter) {
            Text(stringResource(R.string.search_no_result), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(
            start = 12.dp,
            end = 12.dp,
            top = padding.calculateTopPadding() + 4.dp,
            bottom = padding.calculateBottomPadding() + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(results, key = { it.first.id }) { (c, matches) ->
            ChecklistCard(
                checklist = c,
                dark = dark,
                elevated = false,
                onClick = { onOpen(c.id) },
                actions = actions,
                matches = matches,
                dragHandle = null,
            )
        }
    }
}

@Composable
private fun ChecklistCard(
    checklist: Checklist,
    dark: Boolean,
    elevated: Boolean,
    onClick: () -> Unit,
    actions: ChecklistActions,
    dragHandle: (@Composable () -> Unit)?,
    matches: List<ChecklistItem> = emptyList(),
) {
    val accent = Palette.color(checklist.color, dark)
    var menu by remember { mutableStateOf(false) }
    val locale = LocalConfiguration.current.locales[0]
    Card(
        onClick = onClick,
        elevation = CardDefaults.cardElevation(defaultElevation = if (elevated) 8.dp else 1.dp),
        modifier = Modifier.fillMaxWidth().testTag("checklistCard"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accent ?: MaterialTheme.colorScheme.secondaryContainer),
            ) {
                if (checklist.emoji != null) {
                    Text(checklist.emoji, fontSize = 22.sp)
                } else {
                    Text(
                        checklist.title.take(1).uppercase(locale),
                        fontWeight = FontWeight.Bold,
                        color = if (accent != null) Color.Black else MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        checklist.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (checklist.reminder != null) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Filled.Notifications,
                            contentDescription = stringResource(R.string.reminder),
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    if (checklist.totalCount == 0) stringResource(R.string.no_items)
                    else stringResource(R.string.progress_format, checklist.checkedCount, checklist.totalCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (checklist.totalCount > 0) {
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { checklist.checkedCount.toFloat() / checklist.totalCount },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (matches.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        pluralStringResource(R.plurals.matching_items, matches.size, matches.size) + " · " +
                            matches.take(3).joinToString(", ") { it.text },
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more_options))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    MenuEntry(Icons.Filled.Edit, R.string.edit_checklist) { menu = false; actions.onEdit(checklist) }
                    MenuEntry(Icons.Filled.ContentCopy, R.string.duplicate) { menu = false; actions.onDuplicate(checklist) }
                    MenuEntry(Icons.Filled.Share, R.string.share_as_text) { menu = false; actions.onShareText(checklist) }
                    MenuEntry(Icons.Filled.FileUpload, R.string.export_file) { menu = false; actions.onExport(checklist) }
                    MenuEntry(Icons.Filled.Delete, R.string.delete) { menu = false; actions.onDelete(checklist) }
                }
            }
            if (dragHandle != null) dragHandle() else Spacer(Modifier.width(4.dp))
        }
    }
}

@Composable
fun MenuEntry(icon: androidx.compose.ui.graphics.vector.ImageVector, label: Int, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(stringResource(label)) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        onClick = onClick,
    )
}
