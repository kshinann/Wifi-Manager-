package com.measurekit.app.liquid

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.measurekit.app.ui.MeasureKitTheme
import com.measurekit.app.units.UnitSystem
import com.measurekit.app.units.Units
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class LiquidScreenTest {
    @get:Rule val rule = createComposeRule()

    private var units by mutableStateOf(UnitSystem.METRIC)

    private fun show(system: UnitSystem = UnitSystem.METRIC) {
        units = system
        rule.setContent { MeasureKitTheme { LiquidScreen(units) } }
    }

    private fun field(label: String): SemanticsNodeInteraction =
        rule.onNode(hasSetTextAction() and hasText(label, substring = true))

    private fun type(label: String, value: String) = field(label).performTextInput(value)

    private fun shape(label: String) = rule.onNodeWithText(label).performClick()

    private fun percent(fraction: Double) = String.format(Locale.US, "%.0f%% full", fraction * 100)

    /** Checks the three result lines against the [Container] maths and [Units] formatting. */
    private fun assertResults(c: Container, fillMeters: Double, system: UnitSystem) {
        rule.onNodeWithText(Units.liquidVolume(c.liquidVolume(fillMeters), system)).assertExists()
        rule.onNodeWithText("Capacity: ${Units.liquidVolume(c.capacity, system)}").assertExists()
        rule.onNodeWithText(percent(c.fillFraction(fillMeters))).assertExists()
    }

    @Test fun startsWithPromptAndCylinderSelected() {
        show()
        rule.onNodeWithText("Enter the container dimensions to see results.").assertExists()
        rule.onNodeWithText("Bottle / can").assertIsSelected()
        field("Diameter (cm)").assertExists()
        field("Container height (cm)").assertExists()
        field("Liquid height (cm)").assertExists()
    }

    @Test fun cylinderMetric() {
        show()
        type("Diameter", "10")
        type("Container height", "20")
        type("Liquid height", "10")
        val c = Container.Cylinder(0.10, 0.20)
        assertResults(c, 0.10, UnitSystem.METRIC)
        // Sanity check of the expected strings themselves.
        rule.onNodeWithText("785 mL").assertExists()
        rule.onNodeWithText("Capacity: 1.57 L").assertExists()
        rule.onNodeWithText("50% full").assertExists()
    }

    @Test fun boxMetric() {
        show()
        shape("Box / tank")
        type("Length", "30")
        type("Width", "20")
        type("Container height", "25")
        type("Liquid height", "10")
        assertResults(Container.Box(0.30, 0.20, 0.25), 0.10, UnitSystem.METRIC)
        rule.onNodeWithText("6.00 L").assertExists()
        rule.onNodeWithText("Capacity: 15.00 L").assertExists()
        rule.onNodeWithText("40% full").assertExists()
    }

    @Test fun cupMetric() {
        show()
        shape("Cup / bucket")
        type("Bottom diameter", "6")
        type("Top diameter", "9")
        type("Container height", "12")
        type("Liquid height", "6")
        assertResults(Container.Frustum(0.06, 0.09, 0.12), 0.06, UnitSystem.METRIC)
    }

    @Test fun horizontalTankMetric() {
        show()
        shape("Horizontal tank")
        type("Diameter", "100")
        type("Length", "200")
        type("Liquid depth", "25")
        val c = Container.HorizontalCylinder(1.0, 2.0)
        assertResults(c, 0.25, UnitSystem.METRIC)
        rule.onNodeWithText("Capacity: 1570.80 L").assertExists()
    }

    @Test fun cylinderImperial() {
        show(UnitSystem.IMPERIAL)
        field("Diameter (in)").performTextInput("4")
        type("Container height", "8")
        type("Liquid height", "6")
        val inch = Units.METERS_PER_INCH
        assertResults(Container.Cylinder(4 * inch, 8 * inch), 6 * inch, UnitSystem.IMPERIAL)
    }

    @Test fun horizontalTankImperialInGallons() {
        show(UnitSystem.IMPERIAL)
        shape("Horizontal tank")
        type("Diameter", "48")
        type("Length", "96")
        type("Liquid depth", "12")
        val inch = Units.METERS_PER_INCH
        val c = Container.HorizontalCylinder(48 * inch, 96 * inch)
        assertResults(c, 12 * inch, UnitSystem.IMPERIAL)
        rule.onNodeWithText("Capacity: ${Units.liquidVolume(c.capacity, UnitSystem.IMPERIAL)}").assertExists()
        check(Units.liquidVolume(c.capacity, UnitSystem.IMPERIAL).endsWith("gal"))
    }

    @Test fun commaDecimalSeparatorIsAccepted() {
        show()
        type("Diameter", "7,5")
        type("Container height", "10")
        type("Liquid height", "2,5")
        assertResults(Container.Cylinder(0.075, 0.10), 0.025, UnitSystem.METRIC)
    }

    @Test fun lettersAreFilteredOutOfInputs() {
        show()
        type("Diameter", "a1b0c")
        field("Diameter").assert(hasText("10"))
    }

    @Test fun incompleteInputShowsPrompt() {
        show()
        type("Diameter", "10")
        rule.onNodeWithText("Enter the container dimensions to see results.").assertExists()
    }

    @Test fun invalidNumberShowsPromptWithoutCrashing() {
        show()
        type("Diameter", "1.2.3")
        type("Container height", "20")
        type("Liquid height", "5")
        rule.onNodeWithText("Enter the container dimensions to see results.").assertExists()
        field("Diameter").performTextReplacement(".")
        rule.onNodeWithText("Enter the container dimensions to see results.").assertExists()
        field("Diameter").performTextReplacement(",,")
        rule.onNodeWithText("Enter the container dimensions to see results.").assertExists()
    }

    @Test fun zeroDimensionShowsPrompt() {
        show()
        type("Diameter", "0")
        type("Container height", "20")
        rule.onNodeWithText("Enter the container dimensions to see results.").assertExists()
    }

    @Test fun clearingAFieldReturnsToPrompt() {
        show()
        type("Diameter", "10")
        type("Container height", "20")
        rule.onNodeWithText("Capacity: 1.57 L").assertExists()
        field("Diameter").performTextReplacement("")
        rule.onNodeWithText("Enter the container dimensions to see results.").assertExists()
    }

    @Test fun noFillShowsDashAndCapacityOnly() {
        show()
        type("Diameter", "10")
        type("Container height", "20")
        rule.onNodeWithText("—").assertExists()
        rule.onNodeWithText("Capacity: 1.57 L").assertExists()
        rule.onNodeWithText("full", substring = true).assertDoesNotExist()
    }

    @Test fun zeroFillIsEmpty() {
        show()
        type("Diameter", "10")
        type("Container height", "20")
        type("Liquid height", "0")
        rule.onNodeWithText("0 mL").assertExists()
        rule.onNodeWithText("0% full").assertExists()
    }

    /**
     * BUG (minor): a conical glass (bottom diameter 0) is rejected and only the prompt is shown,
     * although Container.Frustum handles it (see LiquidVolumeTest.frustumFromPointIsACone): ifAll()
     * requires every dimension to be > 0, including the cup's bottom diameter.
     */
    @Test fun coneWithZeroBottomDiameterIsAccepted() {
        show()
        shape("Cup / bucket")
        type("Bottom diameter", "0")
        type("Top diameter", "10")
        type("Container height", "12")
        type("Liquid height", "6")
        assertResults(Container.Frustum(0.0, 0.10, 0.12), 0.06, UnitSystem.METRIC)
    }

    @Test fun fillAboveContainerHeightClampsTo100Percent() {
        show()
        type("Diameter", "10")
        type("Container height", "20")
        type("Liquid height", "35")
        rule.onNodeWithText("100% full").assertExists()
        // Liquid volume equals the capacity.
        rule.onNodeWithText("1.57 L").assertExists()
        rule.onNodeWithText("Capacity: 1.57 L").assertExists()
    }

    @Test fun fillAboveDiameterOfHorizontalTankClampsTo100Percent() {
        show()
        shape("Horizontal tank")
        type("Diameter", "50")
        type("Length", "100")
        type("Liquid depth", "80")
        rule.onNodeWithText("100% full").assertExists()
    }

    @Test fun switchingShapeKeepsSharedFieldsAndRecomputes() {
        show()
        type("Diameter", "10")
        type("Container height", "20")
        type("Liquid height", "10")
        shape("Box / tank")
        // Box needs length and width as well.
        rule.onNodeWithText("Enter the container dimensions to see results.").assertExists()
        type("Length", "10")
        type("Width", "10")
        assertResults(Container.Box(0.1, 0.1, 0.2), 0.1, UnitSystem.METRIC)
    }

    @Test fun unitToggleUpdatesFieldLabels() {
        show()
        field("Diameter (cm)").assertExists()
        units = UnitSystem.IMPERIAL
        rule.waitForIdle()
        field("Diameter (in)").assertExists()
    }

    /**
     * BUG (UX): the typed numbers are kept as-is when the unit system changes, so "10 cm" silently
     * becomes "10 in" and the result jumps by 2.54³ ≈ 16×. The physical size should be kept
     * (convert the text) or the fields cleared.
     */
    @Test fun switchingUnitsKeepsThePhysicalVolume() {
        show()
        type("Diameter", "10")
        type("Container height", "20")
        val capacity = Container.Cylinder(0.1, 0.2).capacity
        units = UnitSystem.IMPERIAL
        rule.waitForIdle()
        rule.onNodeWithText("Capacity: ${Units.liquidVolume(capacity, UnitSystem.IMPERIAL)}").assertExists()
    }
}
