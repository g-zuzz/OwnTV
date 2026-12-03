package tv.own.owntv.features.shell

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import tv.own.owntv.core.settings.SettingsRepository.NavSize

class RailReachesTest {

    @Test
    fun `the default Compact rail shows no counts and no details`() {
        assertFalse(railReaches(NavSize.COMPACT, null, NavSize.WIDE))
        assertFalse(railReaches(NavSize.COMPACT, null, NavSize.EXTRA_WIDE))
        assertFalse(railReaches(NavSize.NORMAL, null, NavSize.WIDE))
    }

    @Test
    fun `Wide shows counts, Extra wide shows details as well`() {
        assertTrue(railReaches(NavSize.WIDE, null, NavSize.WIDE))
        assertFalse(railReaches(NavSize.WIDE, null, NavSize.EXTRA_WIDE))
        assertTrue(railReaches(NavSize.EXTRA_WIDE, null, NavSize.WIDE))
        assertTrue(railReaches(NavSize.EXTRA_WIDE, null, NavSize.EXTRA_WIDE))
    }

    @Test
    fun `Widen on focus opens a Compact rail at its own Size`() {
        assertTrue(railReaches(NavSize.COMPACT, NavSize.WIDE, NavSize.WIDE))
        assertTrue(railReaches(NavSize.COMPACT, NavSize.EXTRA_WIDE, NavSize.EXTRA_WIDE))
        assertFalse(railReaches(NavSize.COMPACT, NavSize.NORMAL, NavSize.WIDE))
        // A narrower Widen never shrinks what the rail's own Size shows.
        assertTrue(railReaches(NavSize.EXTRA_WIDE, NavSize.NORMAL, NavSize.EXTRA_WIDE))
    }
}
