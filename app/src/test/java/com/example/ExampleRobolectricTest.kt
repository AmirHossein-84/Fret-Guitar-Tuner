package com.example

import android.content.Context
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.core.designsystem.FretTheme
import com.example.core.model.AccidentalPreference
import com.example.core.model.StringNote
import com.example.core.model.TuningDirection
import com.example.data.tunings.TuningCatalog
import com.example.feature.tuner.TunerScreen
import com.example.feature.tuner.TunerUiState
import com.example.feature.tuner.components.HeadstockVisualizer
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h892dp-xhdpi")
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `app name resource matches Fret`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Fret", appName)
    }

    @Test
    fun `tuner screen renders pitch readout, meter, headstock, and handles string tap`() {
        var selectedString = -1
        composeRule.setContent {
            FretTheme {
                TunerScreen(
                    uiState = TunerUiState(
                        tuning = TuningCatalog.acousticGuitarTunings.first(),
                        hasSignal = true,
                        selectedStringIndex = 0,
                        detectedNoteName = "E",
                        detectedOctave = 2,
                        detectedFrequencyHz = 82.41,
                        targetNoteName = "E",
                        targetOctave = 2,
                        targetFrequencyHz = 82.41,
                        centsDeviation = 0.0,
                        direction = TuningDirection.IN_TUNE,
                        tunedStringIndices = setOf(0),
                    ),
                    hasMicPermission = true,
                    permanentlyDenied = false,
                    onRequestPermission = {},
                    onRetryMic = {},
                    onOpenTunings = {},
                    onOpenSettings = {},
                    onAutoModeChange = {},
                    onSelectString = { selectedString = it },
                    onResetProgress = {},
                    onToggleReferenceTone = {},
                    onCycleWaveform = {},
                    onToggleDebugSim = {},
                    onDebugSimString = {},
                    onDebugSimCents = {},
                    onDebugSimMode = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("fret_wordmark").assertIsDisplayed()
        composeRule.onNodeWithTag("precision_pitch_meter").assertIsDisplayed()
        composeRule.onNodeWithTag("headstock_visualizer").assertIsDisplayed()
        composeRule.onNodeWithText("82.41 Hz").assertIsDisplayed()

        composeRule.onNodeWithTag("string_button_2").performClick()
        composeRule.waitForIdle()
        assertEquals(2, selectedString)
    }

    @Test
    fun `left handed electric has six distinct selectable strings from high to low`() {
        var selected = -1
        composeRule.setContent {
            FretTheme {
                HeadstockVisualizer(
                    tuning = TuningCatalog.electricGuitarTunings.first(),
                    activeStringIndex = null,
                    tunedStringIndices = emptySet(),
                    direction = TuningDirection.NO_SIGNAL,
                    hasSignal = false,
                    detectedMidiNote = null,
                    accidentalPreference = AccidentalPreference.SHARPS,
                    leftHanded = true,
                    onStringSelected = { selected = it },
                    modifier = Modifier.size(320.dp, 330.dp),
                )
            }
        }
        val head = composeRule.onNodeWithTag("headstock_visualizer").fetchSemanticsNode().boundsInRoot
        var bottom = head.top
        for (index in 5 downTo 0) {
            val button = composeRule.onNodeWithTag("string_button_$index")
            val bounds = button.fetchSemanticsNode().boundsInRoot
            org.junit.Assert.assertTrue(bounds.left > head.center.x && bounds.top >= bottom)
            bottom = bounds.bottom
            button.assertIsDisplayed().performClick()
            assertEquals(index, selected)
        }
    }

    @Test
    fun `all eight custom guitar strings remain selectable on a compact headstock`() {
        var selectedString = -1
        val tuning = TuningCatalog.acousticGuitarTunings.first().copy(
            strings = List(8) { index -> StringNote(index, 40 + index) },
            isCustom = true,
        )
        composeRule.setContent {
            FretTheme {
                HeadstockVisualizer(
                    tuning = tuning,
                    activeStringIndex = null,
                    tunedStringIndices = emptySet(),
                    direction = TuningDirection.NO_SIGNAL,
                    hasSignal = false,
                    detectedMidiNote = null,
                    accidentalPreference = AccidentalPreference.SHARPS,
                    leftHanded = false,
                    onStringSelected = { selectedString = it },
                    modifier = Modifier.size(320.dp, 270.dp),
                )
            }
        }
        for (index in 0..7) {
            composeRule.onNodeWithTag("string_button_$index").assertIsDisplayed().performClick()
            assertEquals(index, selectedString)
        }
    }
}
