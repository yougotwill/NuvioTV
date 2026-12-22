package com.nuvio.tv.ui.screens.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubmitIntroRulesTest {

    private val context = SubmitIntroContext(imdbId = "tt1234567", season = 1, episode = 2)

    // ── formatSecondsToMMSS (ported from NuvioMobile) ──────────────────────

    @Test
    fun `formats 84 seconds as 01 colon 24`() {
        assertEquals("01:24", formatSecondsToMMSS(84.0))
    }

    @Test
    fun `formats zero as 00 colon 00`() {
        assertEquals("00:00", formatSecondsToMMSS(0.0))
    }

    @Test
    fun `floors fractional seconds`() {
        assertEquals("01:24", formatSecondsToMMSS(84.9))
        assertEquals("01:00", formatSecondsToMMSS(60.5))
    }

    @Test
    fun `pads single-digit minutes and seconds`() {
        assertEquals("05:07", formatSecondsToMMSS(307.0))
    }

    // ── parseTimeToSeconds (ported from NuvioMobile) ───────────────────────

    @Test
    fun `parses MM SS with a colon separator`() {
        assertEquals(84.0, parseTimeToSeconds("1:24")!!, 0.0)
    }

    @Test
    fun `parses plain seconds`() {
        assertEquals(84.0, parseTimeToSeconds("84")!!, 0.0)
        assertEquals(0.0, parseTimeToSeconds("0")!!, 0.0)
    }

    @Test
    fun `parses dot separator like colon`() {
        assertEquals(84.0, parseTimeToSeconds("1.24")!!, 0.0)
    }

    @Test
    fun `rejects seconds above 59 in a separated value`() {
        assertNull(parseTimeToSeconds("12:99"))
    }

    @Test
    fun `rejects blank and unparseable input`() {
        assertNull(parseTimeToSeconds(""))
        assertNull(parseTimeToSeconds("   "))
        assertNull(parseTimeToSeconds("abc"))
    }

    @Test
    fun `round-trips captured position`() {
        assertEquals(84.0, parseTimeToSeconds(formatSecondsToMMSS(84.0))!!, 0.0)
    }

    // ── nudgeTimeValue ──────────────────────────────────────────────────────

    @Test
    fun `nudges forward by thirty seconds`() {
        assertEquals("01:54", nudgeTimeValue("01:24", 30))
    }

    @Test
    fun `clamps at zero when nudging back past the start`() {
        assertEquals("00:00", nudgeTimeValue("00:10", -30))
    }

    @Test
    fun `nudges back by one second`() {
        assertEquals("00:09", nudgeTimeValue("00:10", -1))
    }

    @Test
    fun `nudges a plain-seconds value forward by one second`() {
        assertEquals("01:25", nudgeTimeValue("84", 1))
    }

    @Test
    fun `no-op for unparseable input`() {
        assertNull(nudgeTimeValue("abc", 30))
    }

    @Test
    fun `no-op for blank input`() {
        assertNull(nudgeTimeValue("", -30))
    }

    // ── submitIntroAvailable ───────────────────────────────────────────────

    @Test
    fun `available for a fully-resolved enabled series episode`() {
        assertTrue(
            submitIntroAvailable(
                contentType = "series",
                season = 1,
                episode = 2,
                submitEnabled = true,
                apiKey = "key",
                context = context
            )
        )
    }

    @Test
    fun `series content type is matched case-insensitively`() {
        assertTrue(
            submitIntroAvailable("SERIES", 1, 2, true, "key", context)
        )
    }

    @Test
    fun `not available for movies (series-only decision)`() {
        assertFalse(
            submitIntroAvailable("movie", 1, 2, true, "key", context)
        )
    }

    @Test
    fun `not available without content type`() {
        assertFalse(
            submitIntroAvailable(null, 1, 2, true, "key", context)
        )
    }

    @Test
    fun `not available without season or episode`() {
        assertFalse(
            submitIntroAvailable("series", null, 2, true, "key", context)
        )
        assertFalse(
            submitIntroAvailable("series", 1, null, true, "key", context)
        )
    }

    @Test
    fun `not available while the setting is off`() {
        assertFalse(
            submitIntroAvailable("series", 1, 2, false, "key", context)
        )
    }

    @Test
    fun `not available with a blank api key`() {
        assertFalse(
            submitIntroAvailable("series", 1, 2, true, "", context)
        )
        assertFalse(
            submitIntroAvailable("series", 1, 2, true, "   ", context)
        )
    }

    @Test
    fun `not available without a resolved context`() {
        assertFalse(
            submitIntroAvailable("series", 1, 2, true, "key", null)
        )
    }
}
