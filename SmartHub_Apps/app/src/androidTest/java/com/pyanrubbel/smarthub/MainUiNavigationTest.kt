package com.pyanrubbel.smarthub

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainUiNavigationTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun hiddenPageDoesNotReceiveInputOrRemainAccessible() {
        var hiddenClicks = 0
        var activeClicks = 0

        composeRule.setContent {
            Box(Modifier.fillMaxSize()) {
                HubPageLayer(visible = false) {
                    Button(
                        onClick = { hiddenClicks++ },
                        modifier = Modifier.fillMaxWidth().height(1000.dp)
                    ) {
                        Text("Hidden action")
                    }
                }
                HubPageLayer(visible = true) {
                    Button(
                        onClick = { activeClicks++ },
                        modifier = Modifier.fillMaxWidth().height(1000.dp)
                    ) {
                        Text("Active action")
                    }
                }
            }
        }

        composeRule.onNodeWithText("Active action").assertIsDisplayed()
        composeRule.onAllNodesWithText("Hidden action").assertCountEquals(0)
        composeRule.onRoot().performTouchInput { click(center) }
        composeRule.runOnIdle {
            assertEquals(0, hiddenClicks)
            assertEquals(1, activeClicks)
        }
    }
}
