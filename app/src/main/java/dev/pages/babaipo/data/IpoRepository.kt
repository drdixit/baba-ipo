package dev.pages.babaipo.data

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

interface IpoRepository {
    suspend fun load(): IpoFeed
    suspend fun gmpHistory(id: String): List<GmpHistory>
}

/** Reads the whole list from one document, so a refresh costs one read. */
class FirestoreIpoRepository : IpoRepository {
    override suspend fun load(): IpoFeed {
        // Without internet, Firestore returns the last copy saved on the phone.
        val doc = FirebaseFirestore.getInstance().document("app/feed").get().await()
        val data = doc.data ?: return IpoFeed(emptyList(), LocalDateTime.now(), doc.metadata.isFromCache)
        return parseFeed(data).copy(fromCache = doc.metadata.isFromCache)
    }

    /** One small document per IPO, read only when someone opens that IPO. */
    override suspend fun gmpHistory(id: String): List<GmpHistory> {
        val doc = FirebaseFirestore.getInstance().collection("gmp").document(id).get().await()
        return doc.data?.let { parseGmpHistory(it) }.orEmpty()
    }
}

/** Days are "2027-01-10" and times are UTC, "2027-01-10T06:30:00Z". One broken IPO must not hide the others. */
fun parseFeed(data: Map<String, Any?>, zone: ZoneId = ZoneId.systemDefault()) = IpoFeed(
    ipos = data.maps("ipos").mapNotNull { runCatching { parseIpo(it, zone) }.getOrNull() },
    updatedAt = data.time("updatedAt", zone),
)

fun parseGmpHistory(data: Map<String, Any?>, zone: ZoneId = ZoneId.systemDefault()) = data.maps("sites").mapNotNull { site ->
    runCatching {
        GmpHistory(site.text("url"), site.maps("points").map { GmpPoint(it.decimal("rupees"), it.time("at", zone)) }.reversed())
    }.getOrNull()
}

private fun parseIpo(m: Map<String, Any?>, zone: ZoneId) = Ipo(
    id = m.text("id"),
    name = m.text("name"),
    board = m.text("board"),
    priceLow = m.int("priceLow"),
    priceHigh = m.int("priceHigh").also { require(it > 0) },
    lotSize = m.int("lotSize"),
    minLots = m.int("minLots"),
    opens = m.day("opens"),
    closes = m.day("closes"),
    allotment = m.day("allotment"),
    lists = m.day("lists"),
    timesSubscribed = (m["timesSubscribed"] as Number?)?.toDouble(),
    issueSize = (m["issueSize"] as Number?)?.toDouble(),
    listingPrice = (m["listingPrice"] as Number?)?.toDouble(),
    nse = m["nse"] as String?,
    bse = m["bse"] as String?,
    gmp = (m["gmp"] as Map<*, *>?)?.let {
        val gmp = it.keyed()
        Gmp(
            rupees = gmp.decimal("rupees"),
            checkedAt = gmp.time("checkedAt", zone),
            sources = gmp.maps("sources").map { s -> GmpSource(s.text("url"), s.decimal("rupees"), s.time("seenAt", zone), (s["was"] as Number?)?.toDouble()) },
        )
    },
)

private fun Map<*, *>.keyed() = entries.associate { (k, v) -> k.toString() to v }
private fun Map<String, Any?>.maps(key: String) = (this[key] as List<*>).map { (it as Map<*, *>).keyed() }
private fun Map<String, Any?>.text(key: String) = this[key] as String
private fun Map<String, Any?>.int(key: String) = (this[key] as Number).toInt()
private fun Map<String, Any?>.decimal(key: String) = (this[key] as Number).toDouble()
private fun Map<String, Any?>.day(key: String) = LocalDate.parse(text(key))
private fun Map<String, Any?>.time(key: String, zone: ZoneId) = LocalDateTime.ofInstant(Instant.parse(text(key)), zone)
