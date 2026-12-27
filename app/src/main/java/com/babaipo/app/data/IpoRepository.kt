package com.babaipo.app.data

import java.time.LocalDateTime

/** Swap [SampleIpoRepository] for one that reads the database; no screen needs to change. */
interface IpoRepository {
    suspend fun load(): IpoFeed
}

/** Made-up companies. Dates follow today so every state stays visible. */
class SampleIpoRepository(private val clock: () -> LocalDateTime = LocalDateTime::now) : IpoRepository {
    override suspend fun load(): IpoFeed {
        val now = clock()
        val today = now.toLocalDate()
        fun day(offset: Long) = today.plusDays(offset)
        fun gmp(value: Int, vararg others: Int, daysOld: Long = 0): Gmp {
            val seen = now.minusDays(daysOld)
            return Gmp(
                rupees = value,
                checkedAt = seen,
                sources = (listOf(value) + others.toList()).mapIndexed { i, v ->
                    GmpSource("https://example.${listOf("com", "org", "net")[i]}/ipo-gmp", v, seen.minusMinutes(20L * i))
                },
                history = (1L..3L).map { GmpDay(seen.toLocalDate().minusDays(it), value - (it * 3).toInt()) },
            )
        }
        return IpoFeed(
            isSample = true,
            updatedAt = now,
            ipos = listOf(
                Ipo("labtech", "Example Labtech", "Mainboard", 512, 539, 27, 1, 1250, day(-1), day(1), day(2), day(4), 12.4, gmp(264, 260, 255)),
                Ipo("energy", "Example Energy", "Mainboard", 310, 326, 46, 1, 3400, day(0), day(2), day(3), day(5), 0.8, gmp(-4, -6)),
                Ipo("foods", "Example Foods", "SME", 102, 108, 1200, 2, 42, day(-2), day(0), day(1), day(3), 3.1),
                Ipo("motors", "Example Motors", "Mainboard", 141, 148, 101, 1, 860, day(3), day(5), day(6), day(8), gmp = gmp(12, 12)),
                Ipo("chemicals", "Example Chemicals", "SME", 88, 93, 1200, 2, 31, day(6), day(8), day(9), day(11), gmp = gmp(6, daysOld = 2)),
                Ipo("textiles", "Example Textiles", "Mainboard", 205, 216, 69, 1, 540, day(-4), day(-2), day(1), day(3), 21.7, gmp(31, 29)),
                Ipo("pharma", "Example Pharma", "Mainboard", 720, 758, 19, 1, 2100, day(-12), day(-10), day(-9), day(-6), 38.2),
            ),
        )
    }
}
