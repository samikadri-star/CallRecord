package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("مسجل المكالمات", appName)
  }

  @Test
  fun `main activity launches and navigates across all screens cleanly`() {
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_advanced_settings_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_auto_record_switch").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_record_button").assertIsDisplayed()

    composeTestRule.onNodeWithTag("nav_tab_recordings").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("recordings_search_input").assertIsDisplayed()

    composeTestRule.onNodeWithTag("nav_tab_settings").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("open_advanced_settings_card").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("advanced_settings_back_button").assertIsDisplayed()

    // Verify Advanced Settings sections and navigate back cleanly
    composeTestRule
      .onNodeWithTag("advanced_settings_list")
      .performScrollToNode(hasTestTag("add_excluded_manual_button"))
    composeTestRule.onNodeWithTag("add_excluded_manual_button").assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("advanced_settings_list")
      .performScrollToNode(hasTestTag("advanced_settings_back_button"))
    composeTestRule.onNodeWithTag("advanced_settings_back_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("open_advanced_settings_card").assertIsDisplayed()
  }
}
