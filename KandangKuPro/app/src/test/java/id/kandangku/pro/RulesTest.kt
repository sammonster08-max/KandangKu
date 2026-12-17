package id.kandangku.pro

import id.kandangku.pro.domain.Rules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RulesTest {
    @Test fun perkiraanSiklusDanKelahiran() {
        assertEquals("2026-01-22", Rules.addDays("2026-01-01", Rules.DEFAULT_CYCLE_DAYS))
        assertEquals("2026-10-11", Rules.addDays("2026-01-01", Rules.DEFAULT_GESTATION_DAYS))
        assertEquals("", Rules.addDays("salah", 1))
    }

    @Test fun rupiahDanAngka() {
        assertEquals("Rp1.500.000", Rules.rupiah(1_500_000))
        assertEquals("-Rp2.000", Rules.rupiah(-2000))
        assertEquals(1_500_000L, Rules.parseMoney("1.500.000"))
        assertNull(Rules.parseMoney("-5"))
        assertNull(Rules.parseMoney("12,5"))
        assertEquals(12.5, Rules.parseDecimal("12,5")!!, 0.0001)
    }

    @Test fun csvDiamankan() {
        assertEquals("\"a\"\"b\"", Rules.csvCell("a\"b"))
        assertEquals("\"'=1+1\"", Rules.csvCell("=1+1"))
    }
}
