package id.kandangku.app

import java.time.LocalDate
import java.time.temporal.ChronoUnit

object CattleMath {
    const val CYCLE_DAYS = 21L
    const val GESTATION_DAYS = 283L

    fun nextHeat(lastHeat: LocalDate, today: LocalDate = LocalDate.now()): LocalDate {
        var next = lastHeat.plusDays(CYCLE_DAYS)
        if (next.isBefore(today)) {
            val days = ChronoUnit.DAYS.between(next, today)
            val cycles = (days + CYCLE_DAYS - 1) / CYCLE_DAYS
            next = next.plusDays(cycles * CYCLE_DAYS)
        }
        return next
    }

    fun dueDate(insemination: LocalDate): LocalDate = insemination.plusDays(GESTATION_DAYS)

    fun gestationDays(insemination: LocalDate, today: LocalDate = LocalDate.now()): Long =
        ChronoUnit.DAYS.between(insemination, today).coerceAtLeast(0)

    fun daysUntil(date: LocalDate, today: LocalDate = LocalDate.now()): Long =
        ChronoUnit.DAYS.between(today, date)
}
