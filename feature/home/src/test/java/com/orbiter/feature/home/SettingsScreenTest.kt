package com.orbiter.feature.home

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Settings must not offer a row that goes nowhere.
 *
 * The reference's `preferences.xml` lists Terms of Service, Privacy Policy, Open Source
 * Licenses, Follow KineMaster, More Apps and Device performance information. This app has no
 * destination for any of them, so they are absent — and this test is what keeps them absent,
 * because a Settings screen is the easiest place in an app to add a label that looks complete.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SettingsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun render(
        versionName: String = "0.9.3",
        projectCount: Int = 3,
        onReset: () -> Unit = {},
    ) {
        composeRule.setContent {
            SettingsScreen(
                versionName = versionName,
                projectCount = projectCount,
                onResetApp = onReset,
                onBack = {},
            )
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `it offers exactly the rows it can honour`() {
        render()
        listOf("settings.back", "settings.version", "settings.projects", "settings.reset")
            .forEach { tag -> composeRule.onNodeWithTag(tag).assertExists() }
    }

    @Test
    fun `it does not offer a row the app has no destination for`() {
        render()
        listOf(
            "settings.terms",
            "settings.privacy",
            "settings.licenses",
            "settings.follow",
            "settings.more-apps",
            "settings.device-info",
            "settings.advanced",
        ).forEach { tag ->
            composeRule.onNodeWithTag(tag).assertDoesNotExist()
        }
    }

    @Test
    fun `reset asks before deleting`() {
        var resets = 0
        render(onReset = { resets++ })

        composeRule.onNodeWithTag("settings.reset").performClick()
        composeRule.waitForIdle()
        assertEquals("opening the dialog must not delete anything", 0, resets)

        composeRule.onNodeWithTag("settings.reset.confirm").performClick()
        composeRule.waitForIdle()
        assertEquals("confirming deletes", 1, resets)
    }

    @Test
    fun `cancelling the dialog deletes nothing`() {
        var resets = 0
        render(onReset = { resets++ })

        composeRule.onNodeWithTag("settings.reset").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings.reset.cancel").performClick()
        composeRule.waitForIdle()

        assertEquals(0, resets)
    }
}
