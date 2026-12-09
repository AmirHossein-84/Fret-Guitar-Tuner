package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.core.designsystem.FretTheme
import com.example.core.model.TuningDirection
import com.example.data.tunings.TuningCatalog
import com.example.feature.tuner.TunerScreen
import com.example.feature.tuner.TunerUiState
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
}
