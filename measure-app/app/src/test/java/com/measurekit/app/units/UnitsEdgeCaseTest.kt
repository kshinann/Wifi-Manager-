package com.measurekit.app.units

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class UnitsEdgeCaseTest {
    private val saved = Locale.getDefault()

    @After fun restoreLocale() = Locale.setDefault(saved)

    @Test fun conversionConstants() {
        assertEquals(Units.METERS_PER_FOOT, 12 * Units.METERS_PER_INCH, 1e-15)
        assertEquals(1.0, Units.MPH_PER_MS * 0.44704, 1e-12)
        assertEquals(Units.LITERS_PER_US_GALLON * 1000, 128 * Units.ML_PER_US_FL_OZ, 1e-9)
    }

    @Test fun lengthSwitchesUnitAtTheBoundaries() {
        assertEquals("99.9 cm", Units.length(0.999, UnitSystem.METRIC))
        assertEquals("1.00 m", Units.length(1.0, UnitSystem.METRIC))
        assertEquals("0.0 cm", Units.length(0.0, UnitSystem.METRIC))
        assertEquals("35.9 in", Units.length(35.9 * Units.METERS_PER_INCH, UnitSystem.IMPERIAL))
        assertEquals("3.28 ft", Units.length(1.0, UnitSystem.IMPERIAL))
    }

    @Test fun formattingIgnoresTheDeviceLocale() {
        Locale.setDefault(Locale.GERMANY)
        assertEquals("1.50 m", Units.length(1.5, UnitSystem.METRIC))
        assertEquals("2.50 L", Units.liquidVolume(0.0025, UnitSystem.METRIC))
        assertEquals("36.0 km/h", Units.speed(10.0, UnitSystem.METRIC))
        Locale.setDefault(Locale.forLanguageTag("ar-EG"))
        assertEquals("1.50 m", Units.length(1.5, UnitSystem.METRIC))
    }

    @Test fun solidVolumeBoundaries() {
        assertEquals("999 cm³", Units.solidVolume(0.000999, UnitSystem.METRIC))
        assertEquals("1.00 L", Units.solidVolume(0.001, UnitSystem.METRIC))
        assertEquals("30.00 L", Units.solidVolume(0.03, UnitSystem.METRIC))
        val cubicFoot = Units.METERS_PER_FOOT * Units.METERS_PER_FOOT * Units.METERS_PER_FOOT
        assertEquals("1.00 ft³", Units.solidVolume(cubicFoot, UnitSystem.IMPERIAL))
        assertEquals("1728 in³", Units.solidVolume(cubicFoot * 0.99999999, UnitSystem.IMPERIAL))
        assertEquals("1 in³", Units.solidVolume(Math.pow(Units.METERS_PER_INCH, 3.0), UnitSystem.IMPERIAL))
    }

    @Test fun liquidVolumeImperialBoundaries() {
        val gallon = Units.LITERS_PER_US_GALLON / 1000
        assertEquals("1.50 gal", Units.liquidVolume(gallon * 1.5, UnitSystem.IMPERIAL))
        assertEquals("64.0 fl oz", Units.liquidVolume(gallon / 2, UnitSystem.IMPERIAL))
        assertEquals("12.0 fl oz", Units.liquidVolume(12 * Units.ML_PER_US_FL_OZ / 1e6, UnitSystem.IMPERIAL))
        assertEquals("0 mL", Units.liquidVolume(0.0, UnitSystem.METRIC))
        assertEquals("1.00 L", Units.liquidVolume(0.001, UnitSystem.METRIC))
    }

    @Test fun speedFormatting() {
        assertEquals("0.0 km/h", Units.speed(0.0, UnitSystem.METRIC))
        assertEquals("100.0 km/h", Units.speed(100 / 3.6, UnitSystem.METRIC))
        assertEquals("60.0 mph", Units.speed(60 * 0.44704, UnitSystem.IMPERIAL))
        assertEquals("km/h", Units.speedUnit(UnitSystem.METRIC))
        assertEquals("mph", Units.speedUnit(UnitSystem.IMPERIAL))
    }

    @Test fun distanceInputRoundTrips() {
        for (s in UnitSystem.entries) for (v in listOf(0.0, 0.5, 2.5, 123.456)) {
            assertEquals(v, Units.metersToDistanceInput(Units.distanceInputToMeters(v, s), s), 1e-12)
        }
        assertEquals(0.762, Units.distanceInputToMeters(2.5, UnitSystem.IMPERIAL), 1e-12)
        assertEquals("m", Units.distanceInputUnit(UnitSystem.METRIC))
        assertEquals("ft", Units.distanceInputUnit(UnitSystem.IMPERIAL))
    }

    @Test fun dimensionInputUnits() {
        assertEquals(0.25, Units.inputToMeters(25.0, UnitSystem.METRIC), 1e-12)
        assertEquals(0.254, Units.inputToMeters(10.0, UnitSystem.IMPERIAL), 1e-12)
        assertEquals("cm", Units.inputLengthUnit(UnitSystem.METRIC))
        assertEquals("in", Units.inputLengthUnit(UnitSystem.IMPERIAL))
    }
}
