package io.github.korrozyf.mychecklists.ui

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.korrozyf.mychecklists.BuildConfig
import io.github.korrozyf.mychecklists.R
import io.github.korrozyf.mychecklists.data.AppSettings
import io.github.korrozyf.mychecklists.data.Checklist
import io.github.korrozyf.mychecklists.data.ChecklistRepository
import io.github.korrozyf.mychecklists.data.ThemeMode
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settingsStore: AppSettings,
    repo: ChecklistRepository,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
) {
    val settings by settingsStore.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingRestore by remember { mutableStateOf<List<Checklist>?>(null) }

    val backupDone = stringResource(R.string.backup_done)
    val backupFailed = stringResource(R.string.backup_failed)
    val restoreDone = stringResource(R.string.restore_done)
    val res = context.resources

    fun showError(messageRes: Int) {
        scope.launch { snackbar.showSnackbar(res.getString(messageRes), duration = SnackbarDuration.Long) }
    }

    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val ok = writeTextToUri(context, uri, repo.exportJson())
            snackbar.showSnackbar(if (ok) backupDone else backupFailed)
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            when (val r = readChecklistFile(context, uri)) {
                is ReadResult.Success -> { pendingRestore = r.checklists }
                is ReadResult.Failure -> showError(r.messageRes)
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            when (val r = readChecklistFile(context, uri)) {
                is ReadResult.Success -> {
                    val n = repo.importChecklists(r.checklists)
                    snackbar.showSnackbar(res.getQuantityString(R.plurals.imported, n, n))
                }
                is ReadResult.Failure -> showError(r.messageRes)
            }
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
                title = { Text(stringResource(R.string.settings)) },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .testTag("settings"),
        ) {
            GroupTitle(R.string.language)
            listOf("en" to "English", "fr" to "Français").forEach { (tag, label) ->
                RadioRow(label, selected = settings.language == tag, tag = "lang_$tag") {
                    if (settings.language != tag) {
                        settingsStore.setLanguage(tag)
                        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
                    }
                }
            }
            HorizontalDivider()
            GroupTitle(R.string.theme)
            listOf(
                ThemeMode.SYSTEM to R.string.theme_system,
                ThemeMode.LIGHT to R.string.theme_light,
                ThemeMode.DARK to R.string.theme_dark,
            ).forEach { (mode, label) ->
                RadioRow(stringResource(label), selected = settings.theme == mode, tag = "theme_${mode.name}") {
                    settingsStore.setTheme(mode)
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.dynamic_colors)) },
                    supportingContent = { Text(stringResource(R.string.dynamic_colors_summary)) },
                    trailingContent = {
                        Switch(checked = settings.dynamicColor, onCheckedChange = { settingsStore.setDynamicColor(it) })
                    },
                    modifier = Modifier.clickable { settingsStore.setDynamicColor(!settings.dynamicColor) },
                )
            }
            HorizontalDivider()
            GroupTitle(R.string.data)
            ActionRow(Icons.Filled.FileDownload, R.string.backup, R.string.backup_summary) {
                backupLauncher.launch("mychecklists-backup-${LocalDate.now()}.json")
            }
            ActionRow(Icons.Filled.Restore, R.string.restore, R.string.restore_summary) {
                restoreLauncher.launch(arrayOf("*/*"))
            }
            ActionRow(Icons.Filled.FileUpload, R.string.import_checklists, R.string.import_summary) {
                importLauncher.launch(arrayOf("*/*"))
            }
            HorizontalDivider()
            GroupTitle(R.string.about)
            ListItem(
                headlineContent = { Text(stringResource(R.string.app_name)) },
                supportingContent = { Text(stringResource(R.string.version_format, BuildConfig.VERSION_NAME)) },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.privacy_title)) },
                supportingContent = { Text(stringResource(R.string.privacy_summary)) },
            )
        }
    }

    pendingRestore?.let { list ->
        ConfirmDialog(
            title = stringResource(R.string.restore),
            message = pluralStringResource(R.plurals.restore_confirm, list.size, list.size),
            confirmLabel = stringResource(R.string.restore),
            onDismiss = { pendingRestore = null },
            onConfirm = {
                repo.replaceAll(list)
                pendingRestore = null
                scope.launch { snackbar.showSnackbar(restoreDone) }
            },
        )
    }
}

@Composable
private fun GroupTitle(res: Int) {
    Text(
        stringResource(res),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp),
    )
}

@Composable
private fun RadioRow(label: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(horizontal = 8.dp)
            .testTag(tag),
    ) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(12.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun ActionRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: Int, summary: Int, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(stringResource(title)) },
        supportingContent = { Text(stringResource(summary)) },
        leadingContent = { Icon(icon, contentDescription = null) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}
