package com.scrambledbytes.canseicctv.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class DvrServiceTest {

    @Test
    fun `normalizes pasted host input`() {
        assertEquals("192.168.1.64", DvrService.normalizeHost("  http://192.168.1.64/ "))
        assertEquals("dvr.local", DvrService.normalizeHost("https://dvr.local/ISAPI?x=1"))
        assertEquals("fe80::1", DvrService.normalizeHost("[fe80::1]"))
        assertEquals("", DvrService.normalizeHost("   "))
    }

    @Test
    fun `parses hikvision UTC result times into local zone`() {
        val zone = ZoneId.of("America/New_York")
        val parsed = DvrService.parseHikTimeToLocal("2024-01-15T15:00:00Z", zone)
        assertEquals(LocalDateTime.of(2024, 1, 15, 10, 0, 0), parsed)
    }

    @Test
    fun `parses hikvision offset and bare result times`() {
        val zone = ZoneId.of("Europe/Lisbon")
        assertEquals(
            LocalDateTime.of(2024, 6, 1, 11, 0, 0),
            DvrService.parseHikTimeToLocal("2024-06-01T10:00:00+00:00", zone),
        )
        assertEquals(
            LocalDateTime.of(2024, 1, 15, 10, 0, 0),
            DvrService.parseHikTimeToLocal("2024-01-15T10:00:00", zone),
        )
        assertNull(DvrService.parseHikTimeToLocal("not a date", zone))
        assertNull(DvrService.parseHikTimeToLocal(null, zone))
    }

    @Test
    fun `parses dahua local timestamps`() {
        assertEquals(
            LocalDateTime.of(2024, 3, 5, 23, 59, 59),
            DvrService.parseDahuaLocal("2024-03-05 23:59:59"),
        )
        assertEquals(
            LocalDateTime.of(2024, 3, 5, 8, 15, 0),
            DvrService.parseDahuaLocal("2024/03/05 08:15:00"),
        )
        assertEquals(
            LocalDateTime.of(2024, 3, 5, 8, 15, 0),
            DvrService.parseDahuaLocal("2024-03-05 08:15:00.000"),
        )
        assertNull(DvrService.parseDahuaLocal(""))
    }

    @Test
    fun `encodes spaces and colons for CGI query parameters`() {
        assertEquals("2024-01-15%2000%3A00%3A00", DvrService.encodeQuery("2024-01-15 00:00:00"))
    }
}
