package com.scrambledbytes.canseicctv.net

import com.scrambledbytes.canseicctv.data.DvrBrand
import com.scrambledbytes.canseicctv.data.DvrProfile
import com.scrambledbytes.canseicctv.data.StreamQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class StreamUrlsTest {

    private fun profile(
        brand: DvrBrand,
        host: String = "192.168.1.64",
        user: String = "admin",
        pass: String = "p@ss:word",
        template: String = "",
    ) = DvrProfile(
        id = "id",
        name = "Test",
        brand = brand,
        host = host,
        httpPort = 80,
        rtspPort = 554,
        username = user,
        password = pass,
        channelCount = 8,
        livePathTemplate = template,
    )

    @Test
    fun `encodes credentials for hikvision live urls`() {
        val p = profile(DvrBrand.HIKVISION)
        val main = StreamUrls.liveUrl(p, channelIndex = 0, quality = StreamQuality.MAIN)
        val sub = StreamUrls.liveUrl(p, channelIndex = 7, quality = StreamQuality.SUB)
        assertEquals("rtsp://admin:p%40ss%3Aword@192.168.1.64:554/Streaming/Channels/101", main)
        assertEquals("rtsp://admin:p%40ss%3Aword@192.168.1.64:554/Streaming/Channels/802", sub)
    }

    @Test
    fun `builds dahua live and playback urls`() {
        val p = profile(DvrBrand.DAHUA, user = "", pass = "")
        assertEquals(
            "rtsp://192.168.1.64:554/cam/realmonitor?channel=3&subtype=1",
            StreamUrls.liveUrl(p, channelIndex = 2, quality = StreamQuality.SUB),
        )
        val start = LocalDateTime.of(2024, 1, 15, 10, 0, 0)
        val end = LocalDateTime.of(2024, 1, 15, 10, 45, 30)
        assertEquals(
            "rtsp://192.168.1.64:554/cam/playback?channel=3&subtype=0&starttime=2024_01_15_10_00_00&endtime=2024_01_15_10_45_30",
            StreamUrls.playbackUrl(p, 2, start, end),
        )
    }

    @Test
    fun `builds generic template with placeholders and injected credentials`() {
        val p = profile(
            brand = DvrBrand.GENERIC,
            user = "viewer",
            pass = "a b",
            template = "rtsp://{host}:{rtspPort}/live/ch{channel}?quality={stream}",
        )
        assertEquals(
            "rtsp://viewer:a%20b@camera.local:8554/live/ch4?quality=1",
            StreamUrls.liveUrl(p.copy(host = "camera.local", rtspPort = 8554), channelIndex = 3, quality = StreamQuality.SUB),
        )
    }

    @Test
    fun `builds native xmeye live url for main and sub streams`() {
        val p = profile(DvrBrand.XMEYE, host = "192.168.68.106", user = "admin", pass = "10machado10")
        assertEquals(
            "rtsp://192.168.68.106:554/user=admin&password=10machado10&channel=1&stream=0.sdp?real_stream",
            StreamUrls.liveUrl(p, channelIndex = 0, quality = StreamQuality.MAIN),
        )
        assertEquals(
            "rtsp://192.168.68.106:554/user=admin&password=10machado10&channel=3&stream=1.sdp?real_stream",
            StreamUrls.liveUrl(p, channelIndex = 2, quality = StreamQuality.SUB),
        )
        assertNull(
            StreamUrls.playbackUrl(
                p, 0,
                LocalDateTime.of(2024, 1, 15, 10, 0),
                LocalDateTime.of(2024, 1, 15, 10, 5),
            ),
        )
    }

    @Test
    fun `generic template without scheme gets rtsp prefix`() {
        val p = profile(DvrBrand.GENERIC, user = "", pass = "", template = "/stream/{channel}")
        assertEquals(
            "rtsp://10.0.0.5:554/stream/2",
            StreamUrls.liveUrl(p.copy(host = "10.0.0.5"), channelIndex = 1, quality = StreamQuality.MAIN),
        )
    }

    @Test
    fun `generic template can place credentials explicitly`() {
        val p = profile(
            brand = DvrBrand.GENERIC,
            user = "u",
            pass = "p",
            template = "rtsp://{user}:{password}@{host}:{rtspPort}/cam/{channel}/{stream}",
        )
        assertEquals(
            "rtsp://u:p@10.0.0.9:554/cam/1/0",
            StreamUrls.liveUrl(p.copy(host = "10.0.0.9"), channelIndex = 0, quality = StreamQuality.MAIN),
        )
    }

    @Test
    fun `hikvision playback converts local time to UTC compact format`() {
        val p = profile(DvrBrand.HIKVISION, user = "", pass = "")
        val zone = ZoneId.of("America/New_York")
        val start = LocalDateTime.of(2024, 1, 15, 10, 0, 0)
        val end = LocalDateTime.of(2024, 1, 15, 11, 30, 0)
        val url = StreamUrls.playbackUrl(p, channelIndex = 1, start = start, end = end, zone = zone)
        assertEquals(
            "rtsp://192.168.1.64:554/Streaming/tracks/201?starttime=20240115T150000Z&endtime=20240115T163000Z",
            url,
        )
    }

    @Test
    fun `hikvision playback preserves DVR path and extra parameters`() {
        val p = profile(DvrBrand.HIKVISION)
        val zone = ZoneId.of("Asia/Kolkata")
        val start = LocalDateTime.of(2024, 6, 1, 10, 0, 0)
        val end = LocalDateTime.of(2024, 6, 1, 10, 5, 0)
        val url = StreamUrls.hikPlaybackUrl(
            profile = p,
            channelIndex = 0,
            start = start,
            end = end,
            playbackPath = "/ISAPI/Streaming/tracks/27?starttime=old&endtime=old&size=1200",
            zone = zone,
        )
        assertEquals(
            "rtsp://admin:p%40ss%3Aword@192.168.1.64:554/ISAPI/Streaming/tracks/27?starttime=20240601T043000Z&endtime=20240601T043500Z&size=1200",
            url,
        )
    }

    @Test
    fun `hikvision isapi time converts local time to UTC`() {
        val zone = ZoneId.of("Asia/Kolkata")
        val local = LocalDateTime.of(2024, 1, 15, 10, 0, 0)
        assertEquals("2024-01-15T04:30:00Z", StreamUrls.hikIsapiUtc(local, zone))
    }

    @Test
    fun `extracts path and query from playback uri`() {
        assertEquals(
            "/Streaming/tracks/101?starttime=20240115T150000Z&endtime=20240115T163000Z",
            StreamUrls.pathAndQueryOf("rtsp://192.168.1.64:554/Streaming/tracks/101?starttime=20240115T150000Z&endtime=20240115T163000Z"),
        )
        assertEquals("/ISAPI/Streaming/tracks/27", StreamUrls.pathAndQueryOf("/ISAPI/Streaming/tracks/27"))
        assertNull(StreamUrls.pathAndQueryOf(""))
        assertNull(StreamUrls.pathAndQueryOf("rtsp://192.168.1.64:554"))
    }

    @Test
    fun `generic profiles have no playback url`() {
        val p = profile(DvrBrand.GENERIC)
        assertNull(StreamUrls.playbackUrl(p, 0, LocalDateTime.now(), LocalDateTime.now().plusMinutes(1)))
        assertEquals(
            "rtsp://192.168.1.64:554/user=admin&password=p%40ss%3Aword&channel=1&stream=0.sdp?real_stream",
            StreamUrls.liveUrl(p, 0, StreamQuality.MAIN),
        )
    }

    @Test
    fun `supports ipv6 host formatting`() {
        val p = profile(DvrBrand.DAHUA, host = "fe80::1", user = "", pass = "")
        assertEquals("rtsp://[fe80::1]:554/cam/realmonitor?channel=1&subtype=0", StreamUrls.liveUrl(p, 0, StreamQuality.MAIN))
        assertEquals("[fe80::1]", StreamUrls.hostForUri("[fe80::1]"))
        assertEquals("[fe80::1]", StreamUrls.hostForUri("fe80::1"))
    }
}
