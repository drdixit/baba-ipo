package dev.pages.babaipo

import dev.pages.babaipo.data.*
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IpoTest {
    private val d = LocalDate.of(2027, 1, 10)
    private val ipo = Ipo("x", "X", "SME", 102, 108, 1200, 2, d, d.plusDays(2), d.plusDays(3), d.plusDays(5))

    @Test fun stageIncludesFirstAndLastDay() {
        assertEquals(Stage.Upcoming, ipo.stage(d.minusDays(1)))
        assertEquals(Stage.Open, ipo.stage(d))
        assertEquals(Stage.Open, ipo.stage(d.plusDays(2)))
        assertEquals(Stage.Closed, ipo.stage(d.plusDays(3)))
        assertEquals(Stage.Closed, ipo.stage(d.plusDays(5)))
        assertEquals(Stage.Listed, ipo.stage(d.plusDays(6)))
        // On the listing day it moves as soon as the first price is known.
        assertEquals(Stage.Listed, ipo.copy(listingPrice = 129.8).stage(d.plusDays(5)))
    }

    @Test fun nextStepFollowsTheIpo() {
        assertEquals("Opens in 3 days", ipo.nextStep(d.minusDays(3)))
        assertEquals("Opens tomorrow", ipo.nextStep(d.minusDays(1)))
        assertEquals("Closes today", ipo.nextStep(d.plusDays(2)))
        assertEquals("Allotment today", ipo.nextStep(d.plusDays(3)))
        assertEquals("Lists tomorrow", ipo.nextStep(d.plusDays(4)))
        assertEquals("Lists today", ipo.nextStep(d.plusDays(5)))
        assertEquals("Listed on 15 Jan", ipo.nextStep(d.plusDays(6)))
        assertEquals("Listed on 15 Jan", ipo.copy(listingPrice = 129.8).nextStep(d.plusDays(5)))
    }

    @Test fun moneyUsesIndianFormat() {
        assertEquals("₹999", rupees(999))
        assertEquals("₹2,59,200", rupees(ipo.minInvestment))
        assertEquals("2 × 1,200 shares", ipo.lot)
        assertEquals("₹1,23,45,678", rupees(12345678))
        assertEquals("−₹4", signedRupees(-4.0))
        assertEquals("+₹264", signedRupees(264.0))
        assertEquals("₹0", signedRupees(0.0))
        assertEquals("+₹14.25", signedRupees(14.25))
        assertEquals("−₹1,234.05", signedRupees(-1234.05))
        assertEquals("₹102–108", ipo.priceBand)
        assertEquals("₹129.80", rupees(129.8))
        assertEquals("₹3,350", rupees(3350.0))
        assertEquals(20, ipo.listingPercent(129.8))
        assertEquals(-10, ipo.listingPercent(97.2))
    }

    @Test fun gmpGoesOldAfterADay() {
        val now = LocalDateTime.of(2027, 1, 10, 12, 0)
        val gmp = Gmp(54.0, now.minusHours(23), emptyList())
        assertEquals(50, ipo.gmpPercent(gmp))
        assertFalse(gmp.checkedAt.isOld(now))
        assertTrue(now.minusHours(24).isOld(now))
    }

    @Test fun timeAgoNeverGoesNegative() {
        val midnight = LocalDateTime.of(2027, 1, 11, 0, 0)
        assertEquals("12:00 AM", midnight.ago(midnight.minusMinutes(1)))
        assertEquals("yesterday, 12:00 AM", midnight.ago(midnight.plusDays(1)))
        assertEquals("2 days ago", midnight.ago(midnight.plusDays(2)))
    }

    @Test fun databaseListIsReadAndBrokenIposAreSkipped() {
        val good = mapOf(
            "id" to "x", "name" to "X", "board" to "SME", "priceLow" to 102L, "priceHigh" to 108L, "lotSize" to 1200L, "minLots" to 2L,
            "opens" to "2027-01-10", "closes" to "2027-01-12", "allotment" to "2027-01-13", "lists" to "2027-01-15",
        )
        val seen = "2027-01-10T06:30:00Z"
        val gmp = mapOf(
            "rupees" to 12L, "checkedAt" to seen,
            "sources" to listOf(mapOf("url" to "https://example.com/ipo", "rupees" to 12.5, "seenAt" to seen)),
        )
        val feed = parseFeed(
            mapOf("updatedAt" to seen, "ipos" to listOf(good, good + ("opens" to "soon"), good - "name", good + mapOf("issueSize" to 435L, "listingPrice" to 129.8, "nse" to "https://n", "bse" to "https://b"), good + ("gmp" to gmp) + ("timesSubscribed" to 3L))),
            ZoneId.of("Asia/Kolkata"),
        )
        val noon = LocalDateTime.of(2027, 1, 10, 12, 0)
        assertEquals(noon, feed.updatedAt)
        val full = ipo.copy(issueSize = 435.0, listingPrice = 129.8, nse = "https://n", bse = "https://b")
        assertEquals("NSE" to "https://n", full.officialPages.first())
        assertEquals(listOf(ipo, full, ipo.copy(timesSubscribed = 3.0, gmp = Gmp(12.0, noon, listOf(GmpSource("https://example.com/ipo", 12.5, noon))))), feed.ipos)
    }

    @Test fun eachWebsiteKeepsItsHistory() {
        val at = LocalDateTime.of(2027, 1, 10, 12, 0)
        val history = parseGmpHistory(
            mapOf("sites" to listOf(
                mapOf("url" to "https://www.a.in/x", "points" to listOf(mapOf("at" to "2027-01-09T18:29:00Z", "rupees" to 8L), mapOf("at" to "2027-01-10T06:30:00Z", "rupees" to 7.5))),
                mapOf("url" to "https://old.in/x", "points" to listOf(mapOf("at" to "2027-01-09T06:30:00Z", "rupees" to 3L))),
                mapOf("url" to "https://broken.in/x"),
            )),
            ZoneId.of("Asia/Kolkata"),
        )
        assertEquals(listOf("10 Jan, 12:00 PM", "9 Jan"), history[0].points.map { it.at.stamp() })
        val gmp = Gmp(7.5, at, listOf(GmpSource("https://b.in/x", 5.0, at), GmpSource("https://a.in/y", 7.5, at, 8.0)))
        // The website behind the big number first, then the others, then those that stopped.
        val before = ipo.copy(gmp = gmp).gmpWebsites(history, d)
        assertEquals(listOf("a.in", "b.in", "old.in"), before.map { it.now.site })
        assertEquals(listOf(2, 0, 1), before.map { it.points.size })
        val listed = ipo.copy(gmp = gmp).gmpWebsites(history, d.plusDays(6))
        assertEquals(listOf(7.5 to 8.0, 3.0 to null), listed.map { it.now.rupees to it.now.was })
        assertEquals("yesterday", history[0].points[1].at.ago(at))
    }

    @Test fun remindersComeOnceAndInTime() {
        val follow = AlertChoices(followed = setOf("x"))
        fun due(today: LocalDate, choices: AlertChoices = follow, sent: Set<String> = emptySet()) = dueReminders(listOf(ipo), choices, sent, today)

        assertTrue(due(d.minusDays(4)).isEmpty())
        assertEquals("Opens in 3 days", due(d.minusDays(3)).single().text)
        assertEquals("Opens tomorrow", due(d.minusDays(1)).single().text)
        assertEquals("Closes tomorrow", due(d.plusDays(1)).single().text)
        // Late follow: both dates are close, but it is still one notification.
        val late = due(d.plusDays(2)).single()
        assertEquals("Closes today. Lists in 3 days", late.text)
        assertTrue(due(d.plusDays(2), sent = late.keys).isEmpty())
        assertTrue(due(d.plusDays(6)).isEmpty())
        assertTrue(due(d, AlertChoices()).isEmpty())
        assertTrue(due(d, follow.copy(reminders = setOf(Reminder.Closes))).isEmpty())
        assertEquals(setOf("x|Lists|2027-01-15"), late.keys.withoutPast(d.plusDays(3)))
    }

    @Test fun onlyARealNewerReleaseIsAnUpdate() {
        assertEquals("0.10.0", versionInTag("https://github.com/drdixit/baba-ipo/releases/tag/v0.10.0"))
        assertEquals(null, versionInTag("https://github.com/drdixit/baba-ipo/releases"))
        assertEquals(null, versionInTag("https://github.com/drdixit/baba-ipo/releases/tag/v1.0-beta"))
        assertTrue(isNewer("0.10.0", "0.9.9"))
        assertTrue(isNewer("1.0.1", "1.0"))
        assertFalse(isNewer("1.0", "1.0.0"))
        assertFalse(isNewer("0.3.9", "0.4.0"))
    }

    @Test fun sourceShowsSiteName() {
        val at = LocalDateTime.of(2027, 1, 10, 12, 0)
        assertEquals("example.com", GmpSource("https://www.example.com/ipo", 1.0, at).site)
        assertEquals("not a url", GmpSource("not a url", 1.0, at).site)
    }
}
