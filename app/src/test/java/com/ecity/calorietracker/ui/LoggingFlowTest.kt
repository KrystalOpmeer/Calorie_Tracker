package com.ecity.calorietracker.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ecity.calorietracker.MainActivity
import com.ecity.calorietracker.data.repository.LogRepository
import com.ecity.calorietracker.data.repository.ProfileRepository
import com.ecity.calorietracker.data.seed.CatalogSeeder
import com.ecity.calorietracker.domain.model.ActivityLevel
import com.ecity.calorietracker.domain.model.BodyDetails
import com.ecity.calorietracker.domain.model.Goal
import com.ecity.calorietracker.domain.model.Meal
import com.ecity.calorietracker.domain.model.Pace
import com.ecity.calorietracker.domain.model.Sex
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import javax.inject.Inject

/**
 * End-to-end logging flow through the real app: Today → search → food sheet → Today,
 * backed by an in-memory database (see TestDataModule). The clock is Monday 09:00.
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@Config(application = HiltTestApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class LoggingFlowTest {

    @get:Rule(order = 0) val hilt = HiltAndroidRule(this)
    @get:Rule(order = 1) val compose: ComposeTestRule = createEmptyComposeRule()

    @Inject lateinit var seeder: CatalogSeeder
    @Inject lateinit var profileRepository: ProfileRepository
    @Inject lateinit var logRepository: LogRepository

    private lateinit var scenario: ActivityScenario<MainActivity>
    private val today = LocalDate.of(2026, 12, 7)

    @Before fun setUp() {
        hilt.inject()
        runBlocking {
            seeder.seedIfNeeded()
            profileRepository.completeOnboarding(
                BodyDetails("Arun", Sex.MALE, 1996, 175.0, 75.0, ActivityLevel.MODERATE, Goal.LOSE, Pace.HALF),
                targetKcal = 2000,
                targetIsManual = true,
            )
        }
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After fun tearDown() = scenario.close()

    private fun waitForText(text: String) = compose.waitUntil(TIMEOUT) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitForDescription(text: String) = compose.waitUntil(TIMEOUT) {
        compose.onAllNodes(hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun openSearchFor(meal: String) {
        waitForDescription("Add food to $meal")
        compose.onNode(hasScrollAction()).performScrollToNode(hasContentDescription("Add food to $meal"))
        compose.onNodeWithContentDescription("Add food to $meal").performClick()
    }

    private fun logIdli(meal: String, extraServingSteps: Int) {
        openSearchFor(meal)
        compose.onNode(hasSetTextAction()).performTextInput("idli")
        waitForText("Idli")
        compose.onNodeWithText("Idli").performClick()
        waitForText("Total: 102 kcal")
        repeat(extraServingSteps) { compose.onNodeWithContentDescription("Increase servings").performClick() }
        compose.onNodeWithText("Add").performClick()
    }

    @Test fun `log a food into lunch from the Today screen`() {
        waitForText("Today")
        openSearchFor("Lunch")

        compose.onNode(hasSetTextAction()).performTextInput("idli")
        waitForText("Idli")
        compose.onNodeWithText("Idli").performClick()

        // Sheet: 1 serving of Idli (102 kcal), meal preselected from the card that was tapped.
        waitForText("Total: 102 kcal")
        compose.onNode(hasText("Lunch") and isSelected()).assertExists()
        compose.onNodeWithContentDescription("Increase servings").performClick()
        compose.onNodeWithText("Total: 153 kcal").assertExists()
        compose.onNodeWithText("Add").performClick()

        // Back on Today with the entry under Lunch and the ring updated.
        waitForDescription("153 of 2000 kcal eaten")
        waitForText("Idli")
        val entries = runBlocking { logRepository.observeEntries(today).first() }
        assertEquals(1, entries.size)
        with(entries.single()) {
            assertEquals(Meal.LUNCH, meal)
            assertEquals("FOOD-003", foodId)
            assertEquals(1.5, servings, 0.0)
            assertEquals(153, kcal)
        }
    }

    @Test fun `delete from the edit sheet and undo restores the entry`() {
        waitForText("Today")
        logIdli("Breakfast", extraServingSteps = 0)
        waitForDescription("102 of 2000 kcal eaten")

        compose.onNodeWithText("Idli").performClick()
        waitForText("Save")
        compose.onNodeWithText("Delete").performClick()
        waitForDescription("0 of 2000 kcal eaten")
        waitForText("Undo")
        compose.onNodeWithText("Undo").performClick()

        waitForDescription("102 of 2000 kcal eaten")
        val entries = runBlocking { logRepository.observeEntries(today).first() }
        assertEquals(listOf(Meal.BREAKFAST), entries.map { it.meal })
    }

    @Test fun `every tappable element has a label and a 48dp touch target`() {
        waitForText("Today")
        logIdli("Breakfast", extraServingSteps = 1)
        waitForDescription("153 of 2000 kcal eaten")
        assertTappablesAccessible("Today")

        openSearchFor("Dinner")
        compose.onNode(hasSetTextAction()).performTextInput("dosa")
        waitForText("Masala Dosa")
        assertTappablesAccessible("Search")
    }

    private fun assertTappablesAccessible(screen: String) {
        val minPx = with(compose.density) { 48.dp.toPx() } - 0.5f
        val nodes = compose.onAllNodes(hasClickAction()).fetchSemanticsNodes()
        // Every tappable node needs a label, on screen or not.
        nodes.forEach { node ->
            assertTrue("$screen: tappable node without a label: ${node.config}", label(node).isNotBlank())
        }
        // Size is only measurable for nodes fully on screen (clipped bounds shrink or vanish).
        val visible = nodes.filter { n ->
            val b = n.boundsInRoot
            b.width >= n.size.width - 1 && b.height >= n.size.height - 1 && b.width > 0 && b.height > 0
        }
        assertTrue("$screen: only ${visible.size} fully visible tappable nodes", visible.size >= 5)
        visible.forEach { node ->
            val label = label(node)
            val bounds = node.touchBoundsInRoot
            assertTrue(
                "$screen: '$label' touch target is ${bounds.width}x${bounds.height}px, below 48dp ($minPx px)",
                bounds.width >= minPx && bounds.height >= minPx,
            )
        }
    }

    private fun label(node: SemanticsNode): String {
        val c = node.config
        return listOfNotNull(
            c.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(),
            c.getOrNull(SemanticsProperties.Text)?.joinToString(),
            c.getOrNull(SemanticsProperties.EditableText)?.text,
            c.getOrNull(SemanticsActions.OnClick)?.label,
        ).joinToString(" ")
    }


    private companion object {
        const val TIMEOUT = 10_000L
    }
}
