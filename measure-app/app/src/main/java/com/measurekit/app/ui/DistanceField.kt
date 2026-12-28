package com.measurekit.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.measurekit.app.MeasurementStore
import com.measurekit.app.units.UnitSystem
import com.measurekit.app.units.Units

/**
 * Text field for a real-world distance, typed in metres or feet, with a shortcut that fills in
 * the last length measured with the AR Length tool. Reports metres, or null when it's empty or invalid.
 */
@Composable
fun DistanceField(
    label: String,
    units: UnitSystem,
    onMeters: (Double?) -> Unit,
    modifier: Modifier = Modifier,
) {
    // The exact value is kept in metres; the text is only how it's shown in the current unit.
    // So switching Metric/Imperial converts the text instead of reinterpreting it, and the
    // "Use AR length" chip keeps full precision.
    var text by rememberSaveable { mutableStateOf("") }
    var meters by rememberSaveable { mutableStateOf<Double?>(null) }
    var textUnits by rememberSaveable { mutableStateOf(units) }
    val arLength by MeasurementStore.lastLengthMeters.collectAsStateWithLifecycle()

    LaunchedEffect(units) {
        if (textUnits != units) {
            meters?.let { text = Units.formatInput(Units.metersToDistanceInput(it, units)) }
            textUnits = units
        }
    }
    val report by rememberUpdatedState(onMeters)
    LaunchedEffect(meters) { report(meters) }

    Column(modifier) {
        OutlinedTextField(
            value = text,
            onValueChange = {
                text = it.filter { c -> c.isDigit() || c == '.' || c == ',' }
                meters = Units.parseInput(text)?.takeIf { v -> v > 0 }?.let { v -> Units.distanceInputToMeters(v, units) }
            },
            label = { Text("$label (${Units.distanceInputUnit(units)})") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
        arLength?.let { ar ->
            AssistChip(
                onClick = {
                    meters = ar
                    text = Units.formatInput(Units.metersToDistanceInput(ar, units))
                },
                label = { Text("Use AR length: ${Units.length(ar, units)}") },
            )
        }
    }
}
