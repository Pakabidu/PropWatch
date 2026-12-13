package uk.dx.propwatch

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SeasonTest {
    @Test fun upFromFirstOfDecemberToEndOfJanuary() {
        assertFalse(Season.christmas(LocalDate.of(2026, 11, 30)))
        assertTrue(Season.christmas(LocalDate.of(2026, 12, 1)))
        assertTrue(Season.christmas(LocalDate.of(2026, 12, 25)))
        assertTrue(Season.christmas(LocalDate.of(2027, 1, 31)))
        assertFalse(Season.christmas(LocalDate.of(2027, 2, 1)))
        assertFalse(Season.christmas(LocalDate.of(2027, 7, 1)))
    }
}
