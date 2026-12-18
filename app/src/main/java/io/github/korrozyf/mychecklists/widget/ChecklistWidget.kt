package io.github.korrozyf.mychecklists.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.CheckBox
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import io.github.korrozyf.mychecklists.R
import io.github.korrozyf.mychecklists.app
import io.github.korrozyf.mychecklists.data.Checklist
import io.github.korrozyf.mychecklists.data.ChecklistLogic
import io.github.korrozyf.mychecklists.ui.MainActivity
import io.github.korrozyf.mychecklists.util.appLocale
import io.github.korrozyf.mychecklists.util.localized

/** Home-screen widget showing the items still to do of one checklist. Tapping an item checks it. */
class ChecklistWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = context.app.repository
        val res = context.localized()
        val locale = context.appLocale()
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        provideContent {
            val data by repo.data.collectAsState()
            val checklistId = currentState(KEY_CHECKLIST_ID)
            val checklist = data.checklists.find { it.id == checklistId }
            GlanceTheme {
                WidgetContent(context, res, locale, checklist, appWidgetId)
            }
        }
    }

    companion object {
        val KEY_CHECKLIST_ID = stringPreferencesKey("checklist_id")

        suspend fun refreshAll(context: Context) {
            runCatching { ChecklistWidget().updateAll(context) }
        }

        fun openIntent(context: Context, checklistId: String?): Intent =
            Intent(context, MainActivity::class.java)
                .setAction(Intent.ACTION_VIEW)
                .setData(Uri.parse("mychecklists://checklist/${checklistId ?: ""}"))
                .putExtra(MainActivity.EXTRA_CHECKLIST_ID, checklistId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

        /** Opens the checklist picker for an already placed widget. */
        fun pickIntent(context: Context, appWidgetId: Int): Intent =
            Intent(context, WidgetConfigActivity::class.java)
                .setData(Uri.parse("mychecklists://widget/$appWidgetId"))
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
}

@Composable
private fun WidgetContent(context: Context, res: Context, locale: java.util.Locale, checklist: Checklist?, appWidgetId: Int) {
    val textColor = GlanceTheme.colors.onSurface
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(GlanceTheme.colors.surface)
            .cornerRadius(16.dp)
            .padding(12.dp),
    ) {
        if (checklist == null) {
            // No checklist chosen yet (or it was deleted): tapping opens the picker for this widget.
            Text(
                text = res.getString(R.string.widget_missing),
                style = TextStyle(color = textColor),
                modifier = GlanceModifier.fillMaxSize()
                    .clickable(actionStartActivity(ChecklistWidget.pickIntent(context, appWidgetId))),
            )
        } else {
            Row(
                modifier = GlanceModifier.fillMaxWidth()
                    .clickable(actionStartActivity(ChecklistWidget.openIntent(context, checklist.id))),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = listOfNotNull(checklist.emoji, checklist.title).joinToString(" "),
                    style = TextStyle(color = textColor, fontWeight = FontWeight.Bold, fontSize = 16.sp),
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight(),
                )
                Text(
                    text = "${checklist.checkedCount}/${checklist.totalCount}",
                    style = TextStyle(color = GlanceTheme.colors.primary, fontWeight = FontWeight.Bold, fontSize = 14.sp),
                )
            }
            Spacer(GlanceModifier.height(6.dp))
            val todo = ChecklistLogic.sections(checklist, locale).todo
            if (todo.isEmpty()) {
                Text(
                    text = res.getString(if (checklist.items.isEmpty()) R.string.widget_empty else R.string.widget_all_done),
                    style = TextStyle(color = textColor),
                )
            } else {
                LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                    items(todo, itemId = { it.id.hashCode().toLong() }) { item ->
                        CheckBox(
                            checked = false,
                            onCheckedChange = actionRunCallback<ToggleItemAction>(
                                actionParametersOf(
                                    ToggleItemAction.KEY_CHECKLIST to checklist.id,
                                    ToggleItemAction.KEY_ITEM to item.id,
                                ),
                            ),
                            text = item.text,
                            style = TextStyle(color = textColor, fontSize = 14.sp),
                            maxLines = 2,
                            modifier = GlanceModifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

class ToggleItemAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val checklistId = parameters[KEY_CHECKLIST] ?: return
        val itemId = parameters[KEY_ITEM] ?: return
        context.app.repository.toggleAndSave(checklistId, itemId)
        ChecklistWidget().update(context, glanceId)
    }

    companion object {
        val KEY_CHECKLIST = ActionParameters.Key<String>("checklist_id")
        val KEY_ITEM = ActionParameters.Key<String>("item_id")
    }
}

class ChecklistWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ChecklistWidget()
}
