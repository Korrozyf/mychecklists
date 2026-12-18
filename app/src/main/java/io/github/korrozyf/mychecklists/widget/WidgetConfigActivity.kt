package io.github.korrozyf.mychecklists.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import io.github.korrozyf.mychecklists.R
import io.github.korrozyf.mychecklists.app
import io.github.korrozyf.mychecklists.data.ChecklistLogic
import io.github.korrozyf.mychecklists.ui.theme.MyChecklistsTheme
import kotlinx.coroutines.launch

/** Lets the user pick the checklist shown by a newly placed widget. */
class WidgetConfigActivity : AppCompatActivity() {

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val appWidgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        setContent {
            val settings by app.settings.settings.collectAsStateWithLifecycle()
            val data by app.repository.data.collectAsStateWithLifecycle()
            MyChecklistsTheme(settings) {
                Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.widget_pick_checklist)) }) }) { padding ->
                    val list = ChecklistLogic.orderedChecklists(data.checklists)
                    if (list.isEmpty()) {
                        Text(stringResource(R.string.widget_no_checklist), modifier = Modifier.padding(padding).padding(24.dp))
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = padding) {
                            items(list, key = { it.id }) { c ->
                                ListItem(
                                    headlineContent = { Text(listOfNotNull(c.emoji, c.title).joinToString(" ")) },
                                    supportingContent = { Text(stringResource(R.string.progress_format, c.checkedCount, c.totalCount)) },
                                    modifier = Modifier.clickable { select(appWidgetId, c.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun select(appWidgetId: Int, checklistId: String) {
        lifecycleScope.launch {
            val glanceId = GlanceAppWidgetManager(this@WidgetConfigActivity).getGlanceIdBy(appWidgetId)
            updateAppWidgetState(this@WidgetConfigActivity, glanceId) { prefs ->
                prefs[ChecklistWidget.KEY_CHECKLIST_ID] = checklistId
            }
            ChecklistWidget().update(this@WidgetConfigActivity, glanceId)
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
            finish()
        }
    }
}
