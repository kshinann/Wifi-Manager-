package com.measurekit.app

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Runs without the camera permission, so the Length/Size/Speed tabs stop at their PermissionGate
 * and never touch ARCore or CameraX (neither can run under Robolectric).
 */
@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun tab(title: String): SemanticsNodeInteraction = rule.onNode(isSelectable() and hasText(title))

    private fun unitToggle(label: String) = rule.onNode(hasClickAction() and hasText(label))

    @Test fun startsOnLengthTabBehindPermissionGate() {
        tab("Length").assertIsSelected()
        // Top bar title + navigation label.
        assertEquals(2, rule.onAllNodesWithText("Length").fetchSemanticsNodes().size)
        rule.onNodeWithText("AR measuring uses the camera to find surfaces and track distances.").assertExists()
        rule.onNodeWithText("Grant permission").assertExists()
        unitToggle("Metric").assertExists()
    }

    @Test fun navigatesToLiquidTab() {
        tab("Liquid").performClick()
        tab("Liquid").assertIsSelected()
        rule.onNodeWithText("Liquid volume").assertExists()
        assertEquals(2, rule.onAllNodesWithText("Liquid").fetchSemanticsNodes().size)
        rule.onNode(hasSetTextAction() and hasText("Diameter (cm)")).assertExists()
    }

    @Test fun navigatesToSizeAndSpeedTabsWithoutCamera() {
        tab("Size").performClick()
        tab("Size").assertIsSelected()
        rule.onNodeWithText("Grant permission").assertExists()
        tab("Speed").performClick()
        rule.onNodeWithText("Live (camera gates)").assertExists()
        rule.onNodeWithText("From video").assertExists()
        rule.onNodeWithText("The speed trap watches two lines in the camera view and times objects crossing them.").assertExists()
    }

    @Test fun speedFromVideoTabShowsPicker() {
        tab("Speed").performClick()
        rule.onNodeWithText("From video").performClick()
        rule.onNodeWithText("Choose video").assertExists()
    }

    @Test fun unitToggleSwitchesBetweenMetricAndImperial() {
        tab("Liquid").performClick()
        unitToggle("Metric").performClick()
        unitToggle("Imperial").assertExists()
        unitToggle("Metric").assertDoesNotExist()
        rule.onNode(hasSetTextAction() and hasText("Diameter (in)")).assertExists()
        unitToggle("Imperial").performClick()
        unitToggle("Metric").assertExists()
        rule.onNode(hasSetTextAction() and hasText("Diameter (cm)")).assertExists()
    }

    @Test fun liquidCalculationThroughTheActivity() {
        tab("Liquid").performClick()
        rule.onNode(hasSetTextAction() and hasText("Diameter (cm)")).performTextInput("10")
        rule.onNode(hasSetTextAction() and hasText("Container height (cm)")).performTextInput("20")
        rule.onNode(hasSetTextAction() and hasText("Liquid height (cm)")).performTextInput("10")
        rule.onNodeWithText("785 mL").assertExists()
        unitToggle("Metric").performClick()
        rule.onNode(hasSetTextAction() and hasText("Diameter (in)")).assertExists()
    }

    @Test fun tabAndUnitsSurviveRecreation() {
        tab("Liquid").performClick()
        unitToggle("Metric").performClick()
        rule.activityRule.scenario.recreate()
        tab("Liquid").assertIsSelected()
        unitToggle("Imperial").assertExists()
    }

    /**
     * BUG (UX): the Liquid screen says "Tip: measure them with the Length or Size tab", but its
     * inputs are held in plain remember{} inside a `when (tool)` branch, so going to another tab and
     * back wipes everything the user typed (same for the selected shape).
     */
    @Test fun liquidInputsSurviveVisitingAnotherTab() {
        tab("Liquid").performClick()
        rule.onNode(hasSetTextAction() and hasText("Diameter (cm)")).performTextInput("10")
        tab("Length").performClick()
        tab("Liquid").performClick()
        rule.onNode(hasSetTextAction() and hasText("Diameter (cm)")).assert(hasText("10"))
    }

    /** Same root cause as [liquidInputsSurviveVisitingAnotherTab]: the chosen shape is reset too. */
    @Test fun liquidShapeSurvivesVisitingAnotherTab() {
        tab("Liquid").performClick()
        rule.onNodeWithText("Box / tank").performClick()
        tab("Size").performClick()
        tab("Liquid").performClick()
        rule.onNodeWithText("Box / tank").assertIsSelected()
    }
}
