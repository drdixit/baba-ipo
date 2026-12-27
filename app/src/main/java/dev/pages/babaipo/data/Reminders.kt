package dev.pages.babaipo.data

import java.time.LocalDate

/** Most IPOs are open for only 3 days, so the closing reminder comes 1 day before. */
enum class Reminder(val label: String, val days: Long) {
    Opens("Opens", 3),
    Closes("Closes", 1),
    Lists("Lists", 3),
}

data class AlertChoices(val followed: Set<String> = emptySet(), val reminders: Set<Reminder> = Reminder.entries.toSet())

/** One notification. [keys] are remembered so the same reminder is never sent twice. */
data class DueReminder(val ipo: Ipo, val text: String, val keys: Set<String>)

/** Any date closer than its reminder still counts, so a late follow or a phone that was off gets its reminder. */
fun dueReminders(ipos: List<Ipo>, choices: AlertChoices, sent: Set<String>, today: LocalDate): List<DueReminder> =
    ipos.filter { it.id in choices.followed }.mapNotNull { ipo ->
        val due = Reminder.entries.filter { it in choices.reminders }.map { it to ipo.date(it) }
            .filter { (reminder, date) -> date in today..today.plusDays(reminder.days) }
            .map { (reminder, date) -> Triple("${ipo.id}|${reminder.name}|$date", reminder, date) }
            .filter { (key) -> key !in sent }
        if (due.isEmpty()) null
        else DueReminder(ipo, due.joinToString(". ") { (_, r, date) -> "${r.label} ${inDays(today, date)}" }, due.map { it.first }.toSet())
    }

/** Drops keys whose date has passed, so the list cannot grow forever. */
fun Set<String>.withoutPast(today: LocalDate) = filter { LocalDate.parse(it.substringAfterLast('|')) >= today }.toSet()

private fun Ipo.date(reminder: Reminder) = when (reminder) {
    Reminder.Opens -> opens
    Reminder.Closes -> closes
    Reminder.Lists -> lists
}
