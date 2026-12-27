package dev.pages.babaipo.data

import java.net.URI
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** Everything the app shows. [fromCache] means the phone was offline and this is its last saved copy. */
data class IpoFeed(val ipos: List<Ipo>, val updatedAt: LocalDateTime, val fromCache: Boolean = false)

data class Ipo(
    val id: String,
    val name: String,
    val board: String,
    val priceLow: Int,
    val priceHigh: Int,
    val lotSize: Int,
    val minLots: Int,
    val opens: LocalDate,
    val closes: LocalDate,
    val allotment: LocalDate,
    val lists: LocalDate,
    val timesSubscribed: Double? = null,
    val gmp: Gmp? = null,
    /** In crore rupees. */
    val issueSize: Double? = null,
    val listingPrice: Double? = null,
    val nse: String? = null,
    val bse: String? = null,
)

/** Grey market premium. Not an official price, so it always carries its sources. */
data class Gmp(
    val rupees: Double,
    val checkedAt: LocalDateTime,
    val sources: List<GmpSource>,
)

/** [was] is the number this website showed before the current one. */
data class GmpSource(val url: String, val rupees: Double, val seenAt: LocalDateTime, val was: Double? = null) {
    val site: String get() = runCatching { URI(url).host.removePrefix("www.") }.getOrDefault(url)
}

/** Every number one website has shown for one IPO, newest first. */
data class GmpHistory(val url: String, val points: List<GmpPoint>)

data class GmpPoint(val rupees: Double, val at: LocalDateTime)

/** One website on the details page. [points] is empty until its history has loaded. */
data class GmpWebsite(val now: GmpSource, val points: List<GmpPoint>)

/** Before listing: websites with a current number first, then those that stopped. After listing only the history is left. */
fun Ipo.gmpWebsites(history: List<GmpHistory>, today: LocalDate): List<GmpWebsite> {
    val past = history.filter { it.points.isNotEmpty() }.map { (url, points) ->
        GmpWebsite(GmpSource(url, points[0].rupees, points[0].at, points.getOrNull(1)?.rupees), points)
    }
    if (stage(today) == Stage.Listed && past.isNotEmpty()) return past
    val current = gmp?.byImportance().orEmpty().map { source -> GmpWebsite(source, past.find { it.now.site == source.site }?.points.orEmpty()) }
    return current + past.filter { old -> current.none { it.now.site == old.now.site } }
}

/** Only the first few websites show at once, so the one with the number people tapped comes first. */
fun Gmp.byImportance() = sources.sortedByDescending { it.rupees == rupees }

enum class Stage(val label: String) { Open("Open"), Upcoming("Upcoming"), Closed("Closed"), Listed("Listed") }

fun Ipo.stage(today: LocalDate) = when {
    today < opens -> Stage.Upcoming
    today <= closes -> Stage.Open
    today <= lists && listingPrice == null -> Stage.Closed
    else -> Stage.Listed
}

/** SME IPOs work differently and cost far more to enter, so only they get a label. */
val Ipo.smeLabel get() = if (board == "SME") " · SME" else ""

/** The one thing that matters next, such as "Closes tomorrow". */
fun Ipo.nextStep(today: LocalDate): String = when {
    today < opens -> "Opens ${inDays(today, opens)}"
    today <= closes -> "Closes ${inDays(today, closes)}"
    today <= allotment -> "Allotment ${inDays(today, allotment)}"
    stage(today) != Stage.Listed -> "Lists ${inDays(today, lists)}"
    else -> "Listed on ${lists.short()}"
}

val Ipo.priceBand get() = if (priceLow == priceHigh) rupees(priceHigh) else "${rupees(priceLow)}–${grouped(priceHigh)}"
/** The fewest lots someone can apply for, and the shares in one: "1 × 56 shares". */
val Ipo.lot get() = "$minLots × ${grouped(lotSize)} shares"
val Ipo.minInvestment get() = priceHigh * lotSize * minLots
fun Ipo.gmpPercent(gmp: Gmp) = (gmp.rupees * 100.0 / priceHigh).roundToInt()
/** How far the first price was above or below the IPO price. */
fun Ipo.listingPercent(price: Double) = ((price - priceHigh) * 100.0 / priceHigh).roundToInt()

/** The stock exchanges' own pages about this IPO. */
val Ipo.officialPages get() = listOfNotNull(nse?.let { "NSE" to it }, bse?.let { "BSE" to it })

/** Data older than a day must not look current. */
fun LocalDateTime.isOld(now: LocalDateTime) = ChronoUnit.HOURS.between(this, now) >= 24

internal fun inDays(today: LocalDate, date: LocalDate) = when (val n = ChronoUnit.DAYS.between(today, date)) {
    0L -> "today"
    1L -> "tomorrow"
    else -> "in $n days"
}

private val dayMonth = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private val clock = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)

fun LocalDate.short(): String = format(dayMonth)

/** Some websites give only a day. The server saves that as the last minute of the day. */
private val LocalDateTime.isWholeDay get() = hour == 23 && minute == 59

/** "22 Dec, 5:10 PM" */
fun LocalDateTime.stamp(): String = toLocalDate().short() + if (isWholeDay) "" else ", ${format(clock)}"

fun LocalDateTime.ago(now: LocalDateTime): String =
    when (val days = ChronoUnit.DAYS.between(toLocalDate(), now.toLocalDate())) {
        1L -> if (isWholeDay) "yesterday" else "yesterday, ${format(clock)}"
        // Below zero happens just after midnight, when data is newer than the screen's clock.
        else -> if (days <= 0) format(clock) else "$days days ago"
    }

fun rupees(n: Int) = (if (n < 0) "−" else "") + "₹" + grouped(abs(n))

/** Paise only when there are any: ₹810 or ₹129.80. */
fun rupees(n: Double): String {
    val paise = (abs(n) * 100).roundToLong()
    val rest = (paise % 100).toInt()
    return "₹" + grouped((paise / 100).toInt()) + if (rest == 0) "" else ".%02d".format(Locale.ENGLISH, rest)
}

/** GMP exactly as the website shows it: +₹264 or +₹14.25. */
fun signedRupees(n: Double): String {
    val amount = rupees(n)
    return (if (amount == "₹0") "" else if (n > 0) "+" else "−") + amount
}
fun signedPercent(n: Int) = (if (n > 0) "+" else if (n < 0) "−" else "") + "${abs(n)}%"

/** Indian digit grouping: 1,29,360. */
fun grouped(n: Int): String {
    val s = n.toString()
    if (s.length <= 3) return s
    val head = s.dropLast(3).reversed().chunked(2).joinToString(",").reversed()
    return "$head,${s.takeLast(3)}"
}
