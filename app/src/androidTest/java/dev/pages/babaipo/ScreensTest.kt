package dev.pages.babaipo

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import dev.pages.babaipo.data.AlertChoices
import dev.pages.babaipo.data.IpoFeed
import dev.pages.babaipo.data.SampleIpoRepository
import dev.pages.babaipo.ui.AlertsScreen
import dev.pages.babaipo.ui.BabaIpoTheme
import dev.pages.babaipo.ui.DetailScreen
import dev.pages.babaipo.ui.ListScreen
import java.time.LocalDateTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
        compose.onNodeWithText("+₹264", useUnmergedTree = true).performClick()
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

    @Test fun smeHasItsOwnGroup() {
        show(FeedState(feed))
        val main = compose.onNodeWithText("Mainboard").assertIsDisplayed().getBoundsInRoot().top
        val sme = compose.onNodeWithText("SME").assertIsDisplayed().getBoundsInRoot().top
        val row = { name: String -> compose.onNodeWithText(name).getBoundsInRoot().top }
        assertTrue(main < row("Example Labtech") && row("Example Energy") < sme && sme < row("Example Foods"))
        // No title for a group without IPOs.
        compose.onNodeWithText("Closed").performClick()
        compose.onNodeWithText("Mainboard").assertIsDisplayed()
        compose.onNodeWithText("SME").assertDoesNotExist()
    }

    @Test fun officialPagesOpenFromTheList() {
        val links = mutableListOf<String>()
        compose.setContent {
            CompositionLocalProvider(LocalUriHandler provides object : UriHandler { override fun openUri(uri: String) { links += uri } }) {
                BabaIpoTheme(false) { ListScreen(FeedState(feed), false, {}, {}, {}, {}, now) }
            }
        }
        compose.onNodeWithText("+₹264", useUnmergedTree = true).performClick()
        listOf("example.com", "NSE", "BSE").forEach { compose.onNodeWithText(it).performClick() }
        assertEquals(listOf("https://example.com/ipo-gmp", "https://www.nseindia.in/labtech", "https://www.bseindia.com/labtech"), links)
    }

    @Test fun listedShowsTheRealPrice() {
        show(FeedState(feed))
        compose.onNodeWithText("Listed").performClick()
        compose.onNodeWithText("Listed at").assertIsDisplayed()
        compose.onNodeWithText("₹810.50").assertIsDisplayed()
        compose.onNodeWithText("+7%").assertIsDisplayed()
        compose.onNodeWithText("Example Textiles").assertDoesNotExist()
        compose.onNodeWithText("Example Pharma").performClick()
        assertEquals("pharma", opened)
    }

    @Test fun refreshSaysUpToDate() {
        show(FeedState(feed, justRefreshed = true))
        compose.onNodeWithText("Up to date").assertIsDisplayed()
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

    @Test fun wholeRowOpensDetailsWhenThereIsNoGmp() {
        show(FeedState(feed))
        compose.onNodeWithText("No GMP yet").performClick()
        assertEquals("foods", opened)
    }

    @Test fun oldFeedSaysWhenItWasUpdated() {
        show(FeedState(feed.copy(updatedAt = now.minusDays(2))))
        compose.onNodeWithText("Updated 2 days ago").assertIsDisplayed()
    }

    @Test fun detailShowsSourcesOnTapAndOnlyDatesStillToCome() {
        compose.setContent {
            BabaIpoTheme(false) {
                DetailScreen(feed.ipos.first { it.id == "labtech" }, true, false, {}, true, {}, {}, now)
            }
        }
        compose.onNodeWithText("Reminder on").assertIsDisplayed()
        compose.onNodeWithText("1 × 27 shares", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("₹1,100 crore").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Opens").assertDoesNotExist()
        compose.onNodeWithText("NSE").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Closes").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("example.com").assertDoesNotExist()
        compose.onNodeWithText("+₹264").performScrollTo().performClick()
        compose.onNodeWithText("example.com").performScrollTo().assertIsDisplayed()
    }

    @Test fun removedIpoSaysNotFoundInsteadOfLoading() {
        compose.setContent { BabaIpoTheme(false) { DetailScreen(null, true, false, {}, false, {}, {}, now) } }
        compose.onNodeWithText("IPO not found").assertIsDisplayed()
    }

    @Test fun failedAlertsDoNotSayNone() {
        compose.setContent {
            BabaIpoTheme(false) { AlertsScreen(null, true, AlertChoices(setOf("labtech")), { _, _ -> }, {}, {}, now.toLocalDate()) }
        }
        compose.onNodeWithText("Couldn't load your reminders. Check your internet.").assertIsDisplayed()
    }

    @Test fun reminderWarnsWhenNotificationsAreOff() {
        var opened = 0
        compose.setContent {
            BabaIpoTheme(false) { DetailScreen(feed.ipos.first(), true, false, {}, true, {}, {}, now, false) { opened++ } }
        }
        compose.onNodeWithText("Notifications are off").assertIsDisplayed()
        compose.onNodeWithText("Turn on").performClick()
        assertEquals(1, opened)
    }

    @Test fun updateHasOneButton() {
        var updates = 0
        compose.setContent {
            BabaIpoTheme(false) { ListScreen(FeedState(feed), false, {}, {}, {}, {}, now, UpdateState.Available) { updates++ } }
        }
        compose.onNodeWithText("Update").performClick()
        assertEquals(1, updates)
    }

    @Test fun switchTurnsDarkModeOnAndOff() {
        show(FeedState(feed))
        val switch = compose.onNodeWithContentDescription("Dark mode")
        switch.assertIsOff().performClick().assertIsOn()
        assertEquals(true, dark.value)
        switch.performClick().assertIsOff()
        compose.onNodeWithText("Baba IPO", ignoreCase = true).assertDoesNotExist()
    }

    @Test fun emptyTabSaysSo() {
        show(FeedState(IpoFeed(emptyList(), now)))
        compose.onNodeWithText("No open IPOs").assertIsDisplayed()
    }
}
