package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.ui.screens.OfflineGateScreen
import com.example.ui.theme.MalaebTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("ملاعب", appName)
  }

  @Test
  fun `offline gate screen renders and handles retry click`() {
    var retried = false
    composeTestRule.setContent {
      MalaebTheme {
        OfflineGateScreen(
          isChecking = false,
          onRetry = { retried = true },
        )
      }
    }

    composeTestRule.onNodeWithTag("offline_gate_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("offline_retry_button").performClick()
    assertTrue(retried)
  }
}
