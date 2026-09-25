package com.example.novastreammobile.ui.main

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** UI smoke tests for [com.example.novastreammobile.ui.main.MainScreen]. */
class MainScreenTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  @Before
  fun setup() {
    composeTestRule.setContent { MainScreen() }
  }

  @Test
  fun navigationTabs_exist() {
    composeTestRule.onNodeWithText("Discover").assertExists()
    composeTestRule.onNodeWithText("Library").assertExists()
    composeTestRule.onNodeWithText("Stats").assertExists()
    composeTestRule.onNodeWithText("Settings").assertExists()
  }
}
