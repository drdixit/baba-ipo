package com.babaipo.app

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.babaipo.app.data.IpoFeed
import com.babaipo.app.data.SampleIpoRepository
import com.babaipo.app.ui.BabaIpoTheme
import com.babaipo.app.ui.ListScreen
import java.time.LocalDateTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ScreensTest {
    @get:Rule val compose = createComposeRule()

    private val now = LocalDateTime.of(2027, 1, 10, 12, 0)
    private val feed = runBlocking { SampleIpoRepository { now }.load() }
    private var refreshed = 0
    private var opened = ""
    private val dark = mutableStateOf(false)

    private fun show(state: FeedState) = compose.setContent {
        val on = dark.value
        BabaIpoTheme(on) { ListScreen(state, on, { dark.value = it }, { refreshed++ }, { opened = it }, {}, now) }
    }

    @Test fun tappingGmpShowsSourcesWithoutLeavingTheList() {
        show(FeedState(feed))
        compose.onNodeWithText("example.com").assertDoesNotExist()
        compose.onNodeWithText("+₹264").performClick()
        compose.onNodeWithText("example.com").assertIsDisplayed()
        assertEquals("", opened)
        compose.onNodeWithText("Example Labtech").performClick()
        assertEquals("labtech", opened)
    }

    @Test fun missingAndOldGmpAreClear() {
        show(FeedState(feed))
        compose.onNodeWithText("No GMP yet").assertIsDisplayed()
        compose.onNodeWithText("Upcoming").performClick()
        compose.onNodeWithText("2 days ago").assertIsDisplayed()
    }

    @Test fun failedFirstLoadCanRetry() {
        show(FeedState(failed = true))
        compose.onNodeWithText("Try again").performClick()
        assertEquals(1, refreshed)
    }

    @Test fun offlineKeepsShowingSavedData() {
        show(FeedState(feed, failed = true))
        compose.onNodeWithText("No connection. Showing data from 12:00 PM").assertIsDisplayed()
        compose.onNodeWithText("Example Labtech").assertIsDisplayed()
    }

    @Test fun switchTurnsDarkModeOnAndOff() {
        show(FeedState(feed))
        val switch = compose.onNodeWithContentDescription("Dark mode")
        switch.assertIsOff().performClick().assertIsOn()
        assertEquals(true, dark.value)
        switch.performClick().assertIsOff()
        compose.onNodeWithText("Baba IPO").assertDoesNotExist()
    }

    @Test fun emptyTabSaysSo() {
        show(FeedState(IpoFeed(emptyList(), now)))
        compose.onNodeWithText("No open IPOs").assertIsDisplayed()
    }
}
