package com.example

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.os.Binder
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.media.AutoMediaLibraryService
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainActivityCrashTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun configureRobolectric() {
        val app = ApplicationProvider.getApplicationContext<YolDostuApplication>()
        shadowOf(app as Application).apply {
            grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
            setComponentNameAndServiceForBindService(
                ComponentName(app, AutoMediaLibraryService::class.java),
                Binder()
            )
        }
    }

    @Test
    fun `launch MainActivity navigate all tabs and import tricky m3u without crashing`() {
        composeRule.waitForIdle()

        // Navigate across all 5 main tabs
        composeRule.onNodeWithTag("nav_tab_routes").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nav_tab_weather").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nav_tab_radio").performClick()
        composeRule.waitForIdle()

        // Open M3U dialog on Radio screen and import an M3U with colliding category names
        composeRule.onNodeWithTag("radio_import_m3u_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("m3u_source_paste").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("m3u_raw_text_input").performScrollTo().performTextInput(
            "#EXTM3U\n" +
                "#EXTINF:-1 group-title=\"Tümü\",Radyo Çakışma\n" +
                "https://stream.example.com/r1.mp3\n" +
                "#EXTINF:-1 group-title=\"Favoriler\",Radyo Fav\n" +
                "https://stream.example.com/r2.mp3"
        )
        composeRule.onNodeWithTag("m3u_import_submit_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("m3u_close_button").performClick()
        composeRule.waitForIdle()

        // Navigate to Live TV tab & import M3U with colliding group names
        composeRule.onNodeWithTag("nav_tab_tv").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tv_import_m3u_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("m3u_source_paste").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("m3u_raw_text_input").performScrollTo().performTextInput(
            "#EXTM3U\n" +
                "#EXTINF:-1 group-title=\"Tümü\",TV Çakışma\n" +
                "https://stream.example.com/tv1.m3u8\n" +
                "#EXTINF:-1 group-title=\"Favoriler\",TV Fav\n" +
                "https://stream.example.com/tv2.m3u8"
        )
        composeRule.onNodeWithTag("m3u_import_submit_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("m3u_close_button").performClick()
        composeRule.waitForIdle()

        // Verify newly added category items did not cause duplicate-key crash
        assert(
            composeRule.onAllNodesWithTag("tv_category_chip_Tümü").fetchSemanticsNodes().size == 1
        )
        assert(
            composeRule.onAllNodesWithTag("tv_category_chip_Favoriler").fetchSemanticsNodes().size == 1
        )

        // Back to Drive tab
        composeRule.onNodeWithTag("nav_tab_drive").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `open youtube and yt music hub switch tabs and return safely`() {
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("quick_tool_youtube").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("youtube_tab_music").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("youtube_tab_apps").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("mirror_start_button").assertExists()
        composeRule.onNodeWithTag("mirror_accessibility_button").assertExists()
        composeRule.onNodeWithTag("apps_search_input").assertExists()
        composeRule.onNodeWithTag("apps_lazy_column")
            .performScrollToNode(hasTestTag("app_shortcut_yt_music"))
        composeRule.onNodeWithTag("app_shortcut_yt_music").assertExists()
        composeRule.onNodeWithTag("apps_lazy_column")
            .performScrollToNode(hasTestTag("app_shortcut_youtube"))
        composeRule.onNodeWithTag("app_shortcut_youtube").assertExists()

        // Tapping YouTube in Uygulamalar keeps user inside YolDostu rather than external app
        composeRule.onNodeWithTag("app_shortcut_youtube").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("youtube_search_input").assertExists()

        composeRule.onNodeWithTag("youtube_back_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("quick_tool_youtube").assertExists()
    }

    @Test
    fun `open ai assistant screen verify voice and chat controls and navigate back safely`() {
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("quick_tool_ai_assistant").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("ai_mic_button").assertExists()
        composeRule.onNodeWithTag("ai_text_input").assertExists()
        composeRule.onNodeWithTag("ai_send_button").assertExists()
        composeRule.onNodeWithTag("ai_handsfree_toggle").assertExists()
        composeRule.onNodeWithTag("ai_tts_toggle").assertExists()

        composeRule.onNodeWithTag("ai_back_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("quick_tool_ai_assistant").assertExists()
    }
}
