package com.pyanrubbel.smarthub

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pyanrubbel.smarthub.ui.theme.SmartHubTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ParkingSensorStatusUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun showsHonestEmptyStateWhenNoEventHasArrived() {
        composeRule.setContent {
            SmartHubTheme {
                ParkingSensorStatusBlock(
                    bleConnected = true,
                    observation = null,
                    nowMillis = 1_000
                )
            }
        }

        composeRule.onNodeWithText("PARKING SENSORS").assertIsDisplayed()
        composeRule.onNodeWithText("No sensor event received").assertIsDisplayed()
        composeRule.onNodeWithText(
            "No RFID, vibration, or vehicle GPS event in this BLE session."
        ).assertIsDisplayed()
    }

    @Test
    fun movementEventIsPresentedAsPossibleMovement() {
        composeRule.setContent {
            SmartHubTheme {
                ParkingSensorStatusBlock(
                    bleConnected = true,
                    observation = ParkingSensorObservation(
                        ParkingSensorEvent.VibrationSuspected(1, 100),
                        receivedAtMillis = 1_000
                    ),
                    nowMillis = 1_000
                )
            }
        }

        composeRule.onNodeWithText("Possible movement detected").assertIsDisplayed()
        composeRule.onNodeWithText(
            "Vibration signal only, not theft confirmation · Received just now"
        ).assertIsDisplayed()
    }
}
