package io.github.korrozyf.mychecklists

import android.graphics.Bitmap
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.core.os.LocaleListCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.korrozyf.mychecklists.data.ThemeMode
import io.github.korrozyf.mychecklists.ui.MainActivity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * End-to-end flow on a device. Screenshots are written to the app's files/shots folder and
 * collected by the CI workflow for visual review.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ChecklistFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<MyChecklistsApp>()
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun setUp() {
        runBlocking { app.repository.replaceAll(emptyList())?.join() }
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            app.settings.setTheme(ThemeMode.LIGHT)
            app.settings.setLanguage("en")
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("en"))
        }
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun tearDown() {
        scenario.close()
    }

    private fun shot(name: String) {
        compose.waitForIdle()
        Thread.sleep(400)
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        val dir = File(app.filesDir, "shots").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun top(tag: String) = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot().top

    private fun addItems(vararg texts: String) {
        texts.forEach {
            compose.onNodeWithTag("addItemField").performTextInput(it)
            compose.onNodeWithTag("addItemField").performImeAction()
            compose.waitUntilAtLeastOneExists(hasTestTag("item_$it"), 5_000)
        }
    }

    @Test
    fun createSortCheckAndBrowse() {
        compose.waitUntilAtLeastOneExists(hasTestTag("newChecklist"), 10_000)
        shot("01-home-empty")

        compose.onNodeWithTag("newChecklist").performClick()
        compose.onNodeWithTag("checklistNameField").performTextInput("Groceries")
        shot("02-new-checklist-dialog")
        compose.onNodeWithTag("confirmDetails").performClick()

        addItems("Pears", "apples", "Bread", "Coffee")
        compose.onNodeWithTag("item_Pears").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("headerChecked"), 5_000)

        // Unchecked items on top, checked items in the bottom section.
        assertTrue(top("item_Coffee") < top("headerChecked"))
        assertTrue(top("headerChecked") < top("item_Pears"))
        // Creation order.
        assertTrue(top("item_apples") < top("item_Bread"))
        assertTrue(top("item_Bread") < top("item_Coffee"))
        shot("03-checklist-creation-order")

        compose.onNodeWithTag("sortButton").performClick()
        shot("04-sort-menu")
        compose.onNodeWithTag("sort_ALPHABETICAL").performClick()
        compose.waitForIdle()
        addItems("Butter")
        assertTrue(top("item_apples") < top("item_Bread"))
        assertTrue(top("item_Bread") < top("item_Butter"))
        assertTrue(top("item_Butter") < top("item_Coffee"))
        shot("05-checklist-alphabetical")

        compose.onNodeWithTag("sortButton").performClick()
        compose.onNodeWithTag("sort_MANUAL").performClick()
        shot("06-checklist-manual")

        // Collapse the checked section.
        compose.onNodeWithTag("headerChecked").performClick()
        compose.waitUntilDoesNotExist(hasTestTag("item_Pears"), 5_000)
        compose.onNodeWithTag("headerChecked").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("item_Pears"), 5_000)

        compose.onNodeWithTag("moreButton").performClick()
        shot("07-checklist-menu")
        compose.onNodeWithText("Reminder").performClick()
        shot("08-reminder-dialog")
        compose.onNodeWithText("Cancel").performClick()

        scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitUntilAtLeastOneExists(hasText("1/5 checked"), 5_000)
        shot("09-home-with-checklist")
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("settings"), 5_000)
        shot("09b-settings")
    }

    @Test
    fun switchLanguageAndTheme() {
        compose.waitUntilAtLeastOneExists(hasTestTag("newChecklist"), 10_000)
        compose.onNodeWithTag("newChecklist").performClick()
        compose.onNodeWithTag("checklistNameField").performTextInput("Trip")
        compose.onNodeWithTag("confirmDetails").performClick()
        addItems("Passport", "Charger")
        compose.onNodeWithTag("item_Charger").performClick()
        scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }

        compose.waitUntilAtLeastOneExists(hasTestTag("checklistCard"), 5_000)
        InstrumentationRegistry.getInstrumentation().runOnMainSync { app.settings.setTheme(ThemeMode.DARK) }
        shot("10-home-dark")

        compose.onNodeWithContentDescription("Settings").assertExists()
        compose.onNodeWithTag("checklistCard").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("item_Passport"), 5_000)
        shot("11-checklist-dark")
        scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }

        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            app.settings.setLanguage("fr")
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("fr"))
        }
        compose.waitUntilAtLeastOneExists(hasText("Nouvelle checklist"), 10_000)
        compose.onNodeWithText("Nouvelle checklist").assertIsDisplayed()
        shot("12-home-french-dark")
        compose.onNodeWithTag("checklistCard").performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("headerChecked"), 5_000)
        compose.onNodeWithText("Cochés (1)").assertIsDisplayed()
        shot("13-checklist-french-dark")
    }
}
