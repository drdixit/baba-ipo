package dev.pages.babaipo.data

import java.time.LocalDateTime

/** Made-up companies. Dates follow today so every state stays visible. */
class SampleIpoRepository(private val clock: () -> LocalDateTime = LocalDateTime::now) : IpoRepository {
    override suspend fun gmpHistory(id: String) = listOf(
        GmpHistory("https://example.com/ipo-gmp", List(7) { GmpPoint(264.0 + 8 * it, clock().minusDays(it.toLong())) }),
    )

    override suspend fun load(): IpoFeed {
        val now = clock()
        val today = now.toLocalDate()
        fun day(offset: Long) = today.plusDays(offset)
        fun gmp(value: Int, vararg others: Int, daysOld: Long = 0): Gmp {
            val seen = now.minusDays(daysOld)
            return Gmp(
                rupees = value.toDouble(),
                checkedAt = seen,
                sources = (listOf(value) + others.toList()).mapIndexed { i, v ->
                    GmpSource("https://example.${listOf("com", "org", "net", "in")[i]}/ipo-gmp", v.toDouble(), seen.minusMinutes(20L * i), if (i == 0) v + 8.0 else null)
                },
            )
        }
        return IpoFeed(
            updatedAt = now,
            ipos = listOf(
                Ipo("labtech", "Example Labtech", "Mainboard", 512, 539, 27, 1, day(-1), day(1), day(2), day(4), 12.4, gmp(264, 260, 255, 251), 1100.0, nse = "https://www.nseindia.in/labtech", bse = "https://www.bseindia.com/labtech"),
                Ipo("energy", "Example Energy", "Mainboard", 310, 326, 46, 1, day(0), day(2), day(3), day(5), 0.8, gmp(-4, -6)),
                Ipo("foods", "Example Foods", "SME", 102, 108, 1200, 2, day(-2), day(0), day(1), day(3), 3.1),
                Ipo("motors", "Example Motors", "Mainboard", 141, 148, 101, 1, day(3), day(5), day(6), day(8), gmp = gmp(12, 12)),
                Ipo("chemicals", "Example Chemicals", "SME", 88, 93, 1200, 2, day(6), day(8), day(9), day(11), gmp = gmp(6, daysOld = 2)),
                Ipo("textiles", "Example Textiles", "Mainboard", 205, 216, 69, 1, day(-4), day(-2), day(1), day(3), 21.7, gmp(31, 29)),
                Ipo("pharma", "Example Pharma", "Mainboard", 720, 758, 19, 1, day(-12), day(-10), day(-9), day(-6), 38.2, listingPrice = 810.5),
            ),
        )
    }
}
