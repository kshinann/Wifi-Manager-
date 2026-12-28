package com.measurekit.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.measurekit.app.MeasurementStore
import com.measurekit.app.units.UnitSystem
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DistanceFieldTest {
    @get:Rule val rule = createComposeRule()

    private var units by mutableStateOf(UnitSystem.METRIC)
    private var reported: Double? = -1.0
    private var reports = 0

    /** MeasurementStore is a process-wide singleton with no reset; clear it between tests. */
    private fun clearStore() {
        val f = MeasurementStore::class.java.getDeclaredField("_lastLengthMeters")
        f.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        (f.get(null) as MutableStateFlow<Double?>).value = null
    }

    @Before fun setUp() = clearStore()
    @After fun tearDown() = clearStore()

    private fun show(system: UnitSystem) {
        units = system
        rule.setContent {
            MeasureKitTheme {
                DistanceField(label = "Distance", units = units, onMeters = { reported = it; reports++ })
            }
        }
        rule.waitForIdle()
    }

    private val field get() = rule.onNode(hasSetTextAction())

    @Test fun reportsNullInitially() {
        show(UnitSystem.METRIC)
        assertNull(reported)
        rule.onNode(hasSetTextAction() and hasText("Distance (m)")).assertExists()
    }

    @Test fun commaDecimalInMetres() {
        show(UnitSystem.METRIC)
        field.performTextInput("2,5")
        rule.waitForIdle()
        assertEquals(2.5, reported!!, 1e-12)
    }

    @Test fun feetAreConvertedToMetres() {
        show(UnitSystem.IMPERIAL)
        rule.onNode(hasSetTextAction() and hasText("Distance (ft)")).assertExists()
        field.performTextInput("2.5")
        rule.waitForIdle()
        assertEquals(0.762, reported!!, 1e-12)
    }

    @Test fun zeroAndGarbageReportNull() {
        show(UnitSystem.METRIC)
        field.performTextInput("3")
        rule.waitForIdle()
        assertEquals(3.0, reported!!, 0.0)
        for (bad in listOf("0", "0.0", ".", "1.2.3", ",")) {
            field.performTextReplacement(bad)
            rule.waitForIdle()
            assertNull("'$bad' should be rejected", reported)
        }
    }

    @Test fun lettersAndMinusAreFiltered() {
        show(UnitSystem.METRIC)
        field.performTextInput("-4x")
        rule.waitForIdle()
        field.assert(hasText("4"))
        assertEquals(4.0, reported!!, 0.0)
    }

    @Test fun noArChipWithoutAMeasurement() {
        show(UnitSystem.METRIC)
        rule.onNodeWithText("Use AR length", substring = true).assertDoesNotExist()
    }

    @Test fun arChipAppearsWhenAMeasurementArrivesAndFillsTheField() {
        show(UnitSystem.METRIC)
        rule.onNodeWithText("Use AR length", substring = true).assertDoesNotExist()
        MeasurementStore.setLastLength(3.21)
        rule.waitForIdle()
        rule.onNodeWithText("Use AR length: 3.21 m").assertExists().performClick()
        rule.waitForIdle()
        field.assert(hasText("3.21"))
        assertEquals(3.21, reported!!, 1e-12)
    }

    @Test fun arChipInImperialFillsFeet() {
        MeasurementStore.setLastLength(1.0)
        show(UnitSystem.IMPERIAL)
        rule.onNodeWithText("Use AR length: 3.28 ft").assertExists().performClick()
        rule.waitForIdle()
        field.assert(hasText("3.281"))
        // The exact AR value is reported, not the rounded text.
        assertEquals(1.0, reported!!, 1e-12)
    }

    /**
     * BUG (precision): the chip label shows "12.3 cm" but the field is filled with "0.12" (m),
     * i.e. 2.4 % short. Short references (video speed) inherit this error.
     */
    @Test fun arChipKeepsCentimetrePrecision() {
        MeasurementStore.setLastLength(0.123)
        show(UnitSystem.METRIC)
        rule.onNodeWithText("Use AR length: 12.3 cm").assertExists().performClick()
        rule.waitForIdle()
        assertEquals(0.123, reported!!, 0.0005)
    }

    @Test fun unitToggleReportsAgain() {
        show(UnitSystem.METRIC)
        field.performTextInput("10")
        rule.waitForIdle()
        assertEquals(10.0, reported!!, 0.0)
        units = UnitSystem.IMPERIAL
        rule.waitForIdle()
        // The value is kept; the text is converted to feet.
        assertEquals(10.0, reported!!, 1e-12)
        field.assert(hasText("32.808"))
    }
}
