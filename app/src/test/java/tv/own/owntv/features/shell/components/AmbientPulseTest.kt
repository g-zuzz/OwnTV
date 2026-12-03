package tv.own.owntv.features.shell.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AmbientPulseTest {

    @Test
    fun `swells over six seconds and runs back over the next six`() {
        assertEquals(0f, pulseSwell(0), 1e-4f)
        assertEquals(1f, pulseSwell(6_000), 1e-4f)
        assertEquals(0f, pulseSwell(12_000), 1e-4f)
        // The way back retraces the way out.
        assertEquals(pulseSwell(2_000), pulseSwell(10_000), 1e-4f)
        assertEquals(pulseSwell(4_500), pulseSwell(7_500), 1e-4f)
    }

    @Test
    fun `repeats every twelve seconds and stays within its range`() {
        assertEquals(pulseSwell(3_000), pulseSwell(15_000), 1e-4f)
        for (ms in 0L..24_000L step 100L) {
            val s = pulseSwell(ms)
            assertTrue("$ms -> $s", s in 0f..1f)
        }
    }
}
