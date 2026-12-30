package gamesiteonline.cineNova

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

class GuestTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun capture(name: String) {
        rule.waitForIdle()
        // A software-emulated display may present the frame after Compose semantics settle.
        android.os.SystemClock.sleep(2500)
        val test = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
        val bitmap = checkNotNull(test.uiAutomation.takeScreenshot())
        test.targetContext.openFileOutput("$name.png", 0).use {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }

    @Test
    fun guestTabs() {
        rule.mainClock.autoAdvance = true
        rule.waitUntil(60000) {
            rule.onAllNodesWithText("Skip").fetchSemanticsNodes().isNotEmpty() ||
                rule.onAllNodesWithText("Home").fetchSemanticsNodes().isNotEmpty()
        }
        if (rule.onAllNodesWithText("Skip").fetchSemanticsNodes().isNotEmpty()) {
            capture("welcome")
            rule.onNodeWithText("Skip").performClick()
        }
        rule.waitUntil(30000) { rule.onAllNodesWithText("Home").fetchSemanticsNodes().isNotEmpty() }
        capture("home")
        rule.onAllNodesWithText("My Library")[0].performClick()
        rule.onNodeWithText("Watchlist").assertIsDisplayed()
        rule.onAllNodesWithText("Profile")[0].performClick()
        rule.onNodeWithText("Guest").assertIsDisplayed()
        rule.onNodeWithText("Kiswahili").performClick()
        rule.waitUntil(30000) {
            rule.onAllNodesWithText("Mgeni").fetchSemanticsNodes().isNotEmpty()
        }
        capture("profile-sw")
        rule.onNodeWithText("English").performClick()
        rule.waitUntil(30000) {
            rule.onAllNodesWithText("Guest").fetchSemanticsNodes().isNotEmpty()
        }
    }
}
