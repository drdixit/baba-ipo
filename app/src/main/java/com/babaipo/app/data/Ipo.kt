package com.babaipo.app.data

import java.net.URI
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Everything the app shows. The database will return this same shape. */
data class IpoFeed(val ipos: List<Ipo>, val updatedAt: LocalDateTime, val isSample: Boolean = false)

data class Ipo(
    val id: String,
    val name: String,
    val board: String,
    val priceLow: Int,
    val priceHigh: Int,
    val lotSize: Int,
    val minLots: Int,
    val issueSizeCrore: Int,
    val opens: LocalDate,
    val closes: LocalDate,
    val allotment: LocalDate,
    val lists: LocalDate,
    val timesSubscribed: Double? = null,
    val gmp: Gmp? = null,
)

/** Grey market premium. Unofficial, so it always carries its sources. */
data class Gmp(
    val rupees: Int,
    val checkedAt: LocalDateTime,
    val sources: List<GmpSource>,
    val history: List<GmpDay> = emptyList(),
)

data class GmpSource(val url: String, val rupees: Int, val seenAt: LocalDateTime) {
    val site: String get() = runCatching { URI(url).host.removePrefix("www.") }.getOrDefault(url)
}

data class GmpDay(val date: LocalDate, val rupees: Int)

enum class Stage(val label: String) { Open("Open"), Upcoming("Upcoming"), Past("Past") }

fun Ipo.stage(today: LocalDate) = when {
    today < opens -> Stage.Upcoming
    today <= closes -> Stage.Open
    else -> Stage.Past
}

/** The one thing that matters next, such as "Closes tomorrow". */
fun Ipo.nextStep(today: LocalDate): String = when {
    today < opens -> "Opens ${inDays(today, opens)}"
    today <= closes -> "Closes ${inDays(today, closes)}"
    today <= allotment -> "Allotment ${inDays(today, allotment)}"
    today <= lists -> "Lists ${inDays(today, lists)}"
    else -> "Listed on ${lists.short()}"
}

val Ipo.priceBand get() = if (priceLow == priceHigh) rupees(priceHigh) else "${rupees(priceLow)}–${grouped(priceHigh)}"
val Ipo.minInvestment get() = priceHigh * lotSize * minLots
fun Ipo.gmpPercent(gmp: Gmp) = (gmp.rupees * 100.0 / priceHigh).roundToInt()

/** GMP moves daily, so a number older than a day must not look current. */
fun Gmp.isOld(now: LocalDateTime) = ChronoUnit.HOURS.between(checkedAt, now) >= 24

private fun inDays(today: LocalDate, date: LocalDate) = when (val n = ChronoUnit.DAYS.between(today, date)) {
    0L -> "today"
    1L -> "tomorrow"
    else -> "in $n days"
}

private val dayMonth = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private val clock = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)

fun LocalDate.short(): String = format(dayMonth)

fun LocalDateTime.ago(now: LocalDateTime): String =
    when (val days = ChronoUnit.DAYS.between(toLocalDate(), now.toLocalDate())) {
        0L -> format(clock)
        1L -> "yesterday, ${format(clock)}"
        else -> "$days days ago"
    }

fun rupees(n: Int) = (if (n < 0) "−" else "") + "₹" + grouped(abs(n))
fun signedRupees(n: Int) = (if (n > 0) "+" else "") + rupees(n)
fun signedPercent(n: Int) = (if (n > 0) "+" else if (n < 0) "−" else "") + "${abs(n)}%"

/** Indian digit grouping: 1,29,360. */
fun grouped(n: Int): String {
    val s = n.toString()
    if (s.length <= 3) return s
    val head = s.dropLast(3).reversed().chunked(2).joinToString(",").reversed()
    return "$head,${s.takeLast(3)}"
}
