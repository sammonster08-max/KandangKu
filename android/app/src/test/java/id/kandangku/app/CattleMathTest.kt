package id.kandangku.app

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class CattleMathTest {
    @Test
    fun nextHeatMovesForwardInTwentyOneDayCycles() {
        assertEquals(
            LocalDate.parse("2026-03-05"),
            CattleMath.nextHeat(LocalDate.parse("2026-01-01"), LocalDate.parse("2026-03-01"))
        )
    }

    @Test
    fun nextHeatKeepsExactCycleDate() {
        assertEquals(
            LocalDate.parse("2026-02-12"),
            CattleMath.nextHeat(LocalDate.parse("2026-01-01"), LocalDate.parse("2026-02-12"))
        )
    }

    @Test
    fun gestationDueDateUsesTwoHundredEightyThreeDays() {
        assertEquals(
            LocalDate.parse("2026-10-11"),
            CattleMath.dueDate(LocalDate.parse("2026-01-01"))
        )
    }

    @Test
    fun gestationAgeNeverGoesBelowZero() {
        assertEquals(
            0L,
            CattleMath.gestationDays(LocalDate.parse("2026-06-01"), LocalDate.parse("2026-05-01"))
        )
    }
}
