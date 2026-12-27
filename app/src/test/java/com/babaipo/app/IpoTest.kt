package com.babaipo.app

import com.babaipo.app.data.*
import java.time.LocalDate
import java.time.LocalDateTime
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
    }

    @Test fun nextStepFollowsTheIpo() {
        assertEquals("Opens in 3 days", ipo.nextStep(d.minusDays(3)))
        assertEquals("Opens tomorrow", ipo.nextStep(d.minusDays(1)))
        assertEquals("Closes today", ipo.nextStep(d.plusDays(2)))
        assertEquals("Allotment today", ipo.nextStep(d.plusDays(3)))
        assertEquals("Lists tomorrow", ipo.nextStep(d.plusDays(4)))
        assertEquals("Listed on 15 Jan", ipo.nextStep(d.plusDays(6)))
    }

    @Test fun moneyUsesIndianFormat() {
        assertEquals("₹999", rupees(999))
        assertEquals("₹2,59,200", rupees(ipo.minInvestment))
        assertEquals("₹1,23,45,678", rupees(12345678))
        assertEquals("−₹4", signedRupees(-4))
        assertEquals("+₹264", signedRupees(264))
        assertEquals("₹0", signedRupees(0))
        assertEquals("₹102–108", ipo.priceBand)
    }

    @Test fun gmpGoesOldAfterADay() {
        val now = LocalDateTime.of(2027, 1, 10, 12, 0)
        val gmp = Gmp(54, now.minusHours(23), emptyList())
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

    @Test fun sourceShowsSiteName() {
        val at = LocalDateTime.of(2027, 1, 10, 12, 0)
        assertEquals("example.com", GmpSource("https://www.example.com/ipo", 1, at).site)
        assertEquals("not a url", GmpSource("not a url", 1, at).site)
    }
}
