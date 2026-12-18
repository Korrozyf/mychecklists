package io.github.korrozyf.mychecklists.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.korrozyf.mychecklists.R
import io.github.korrozyf.mychecklists.app
import io.github.korrozyf.mychecklists.data.AppSettings
import io.github.korrozyf.mychecklists.data.Checklist
import io.github.korrozyf.mychecklists.ui.theme.MyChecklistsTheme
import io.github.korrozyf.mychecklists.ui.theme.isAppInDarkTheme
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    /** Checklist to open, requested by a notification or a widget. */
    private val openRequest = mutableStateOf<String?>(null)

    /** File received from another app ("Open with" / "Share"), to import after confirmation. */
    private val importRequest = mutableStateOf<Uri?>(null)

    @OptIn(ExperimentalComposeUiApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        syncLanguage()
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            val settings by app.settings.settings.collectAsStateWithLifecycle()
            MyChecklistsTheme(settings) {
                // Test tags are exposed as resource ids so that UI Automator can drive the release build.
                Surface(Modifier.semantics { testTagsAsResourceId = true }) {
                    AppNavigation(openRequest, importRequest, isAppInDarkTheme(settings))
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        intent ?: return
        intent.getStringExtra(EXTRA_CHECKLIST_ID)?.takeIf { it.isNotBlank() }?.let { openRequest.value = it }
        val fileUri: Uri? = when (intent.action) {
            Intent.ACTION_VIEW -> intent.data?.takeIf { it.scheme == "content" || it.scheme == "file" }
            Intent.ACTION_SEND -> if (Build.VERSION.SDK_INT >= 33) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            else -> null
        }
        if (fileUri != null) importRequest.value = fileUri
    }

    /**
     * English is the default language, whatever the language of the phone. The choice made in the
     * app (or in the system per-app language settings on Android 13+) is kept in both places.
     */
    private fun syncLanguage() {
        val settings = app.settings
        val appLocales = AppCompatDelegate.getApplicationLocales()
        if (appLocales.isEmpty) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(settings.settings.value.language))
        } else {
            val current = AppSettings.languageOf(appLocales[0]?.language)
            if (current != settings.settings.value.language) settings.setLanguage(current)
            if (appLocales[0]?.language != current) {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(current))
            }
        }
    }

    companion object {
        const val EXTRA_CHECKLIST_ID = "io.github.korrozyf.mychecklists.extra.CHECKLIST_ID"
    }
}

@Composable
private fun AppNavigation(openRequest: MutableState<String?>, importRequest: MutableState<Uri?>, dark: Boolean) {
    val context = LocalContext.current
    val app = context.app
    val repo = app.repository
    val data by repo.data.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var currentId by rememberSaveable { mutableStateOf<String?>(null) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<List<Checklist>?>(null) }

    LaunchedEffect(openRequest.value) {
        openRequest.value?.let { id ->
            if (data.checklists.any { it.id == id }) {
                currentId = id
                showSettings = false
            }
            openRequest.value = null
        }
    }
    LaunchedEffect(importRequest.value) {
        importRequest.value?.let { uri ->
            importRequest.value = null
            when (val r = readChecklistFile(context, uri)) {
                is ReadResult.Success -> { pendingImport = r.checklists }
                is ReadResult.Failure -> launch {
                    snackbar.showSnackbar(context.getString(r.messageRes), duration = SnackbarDuration.Long)
                }
            }
            Unit
        }
    }

    val current = currentId?.let { id -> data.checklists.find { it.id == id } }
    when {
        showSettings -> {
            BackHandler { showSettings = false }
            SettingsScreen(app.settings, repo, snackbar, onBack = { showSettings = false })
        }
        current != null -> {
            BackHandler { currentId = null }
            ChecklistScreen(
                checklist = current,
                repo = repo,
                dark = dark,
                snackbar = snackbar,
                onBack = { currentId = null },
                onOpen = { currentId = it },
            )
        }
        else -> HomeScreen(
            repo = repo,
            dark = dark,
            snackbar = snackbar,
            onOpen = { currentId = it },
            onSettings = { showSettings = true },
        )
    }

    pendingImport?.let { list ->
        val importedMsg = pluralStringResource(R.plurals.imported, list.size, list.size)
        ConfirmDialog(
            title = stringResource(R.string.import_checklists),
            message = pluralStringResource(R.plurals.import_confirm, list.size, list.size) + "\n\n" +
                list.take(5).joinToString("\n") { "• " + listOfNotNull(it.emoji, it.title).joinToString(" ") },
            confirmLabel = stringResource(R.string.import_action),
            destructive = false,
            onDismiss = { pendingImport = null },
            onConfirm = {
                repo.importChecklists(list)
                pendingImport = null
                currentId = null
                showSettings = false
                scope.launch { snackbar.showSnackbar(importedMsg) }
            },
        )
    }
}
