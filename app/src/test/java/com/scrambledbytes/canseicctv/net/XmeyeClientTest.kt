package com.scrambledbytes.canseicctv.net

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.LocalDate
import java.time.LocalDateTime

class XmeyeClientTest {

    @Test
    fun `sofia hash matches known vectors`() {
        assertEquals("tlJwpbo6", XmeyeClient.sofiaHash(""))
        assertEquals("nTBCS19C", XmeyeClient.sofiaHash("123456"))
        assertEquals("6ngcozCL", XmeyeClient.sofiaHash("10machado10"))
    }

    @Test
    fun `packs and parses 20 byte headers`() {
        val header = XmeyeClient.buildHeader(type = 1440, payloadLength = 140, sessionId = 7, sequence = 3)
        assertEquals(20, header.size)
        assertEquals(0xFF, header[0].toInt() and 0xFF)
        assertEquals(0x00, header[1].toInt() and 0xFF)
        val parsed = XmeyeClient.parseHeader(header)
        assertEquals(0xFF, parsed.magic)
        assertEquals(0, parsed.version)
        assertEquals(7, parsed.sessionId)
        assertEquals(3, parsed.sequence)
        assertEquals(1440, parsed.type)
        assertEquals(140, parsed.payloadLength)
    }

    @Test
    fun `login payload is 72 bytes with padded username hash and ids`() {
        val payload = XmeyeClient.buildLoginPayload("admin", "10machado10")
        assertEquals(72, payload.size)
        assertEquals("admin", String(payload, 0, 5))
        assertEquals(0, payload[5].toInt())
        assertEquals("6ngcozCL", String(payload, 32, 8))
        assertEquals(0, payload[40].toInt())
        val buffer = ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(1, buffer.getInt(64))
        assertEquals(2, buffer.getInt(68))
    }

    @Test
    fun `parses successful binary login response`() {
        val payload = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(4).putInt(20).putInt(100).putInt(0).putInt(0x2b).putInt(0)
            .array()
        val info = XmeyeClient.parseLoginResponse(payload)
        assertEquals(4, info.channelCount)
        assertEquals(20, info.aliveIntervalSeconds)
        assertEquals(0x2b, info.sessionId)
    }

    @Test
    fun `login error codes map to auth errors`() {
        val payload = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(0).putInt(0).putInt(203).putInt(0).putInt(0).putInt(0)
            .array()
        try {
            XmeyeClient.parseLoginResponse(payload)
            fail("Expected auth error")
        } catch (e: DvrException) {
            assertEquals(DvrErrorKind.AUTH, e.kind)
        }
    }

    @Test
    fun `search payload is 140 bytes and patches session channel and day`() {
        val payload = XmeyeClient.buildSearchPayload(7, 2, LocalDate.of(2026, 12, 16))
        assertEquals(140, payload.size)
        val buffer = ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(7, buffer.getInt(0))
        assertEquals(0, buffer.getInt(4))
        // Channel index sits at the start of the 128-byte search struct (wire offset 12).
        assertEquals(2, buffer.getInt(12))
        assertEquals("h264", String(payload, 16, 4))
        assertEquals(0x2a, buffer.getInt(40))
        assertEquals(0xffff, buffer.getInt(72))
        // Start block: year, month, day, reserved, hour, min, sec, reserved.
        assertEquals(2026, buffer.getInt(76))
        assertEquals(12, buffer.getInt(80))
        assertEquals(16, buffer.getInt(84))
        assertEquals(0, buffer.getInt(92))
        assertEquals(0, buffer.getInt(96))
        assertEquals(0, buffer.getInt(100))
        // End block.
        assertEquals(2026, buffer.getInt(108))
        assertEquals(12, buffer.getInt(112))
        assertEquals(16, buffer.getInt(116))
        assertEquals(23, buffer.getInt(124))
        assertEquals(59, buffer.getInt(128))
        assertEquals(59, buffer.getInt(132))
    }

    @Test
    fun `parses search response records with 184 byte layout`() {
        val payload = ByteArray(20 + 184 * 2 + 32)
        val buffer = ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putInt(0, 7)
        buffer.putInt(4, 100)
        buffer.putInt(16, 2)
        writeRecord(
            payload, 20, channel = 0,
            path = "/idea0/2026-12-16/001/10.00.00-10.05.00[R][@1][0].h264",
            sizeKb = 100,
            start = LocalDateTime.of(2026, 12, 16, 10, 0, 0),
            end = LocalDateTime.of(2026, 12, 16, 10, 5, 0),
        )
        writeRecord(
            payload, 20 + 184, channel = 1,
            path = "/idea0/2026-12-16/002/11.00.00-11.30.00[H][@2][0].h264",
            sizeKb = 250,
            start = LocalDateTime.of(2026, 12, 16, 11, 0, 0),
            end = LocalDateTime.of(2026, 12, 16, 11, 30, 0),
        )
        val records = XmeyeClient.parseSearchResponse(payload, channelIndex = 1)
        assertEquals(2, records.size)
        // Firmware leaves the record channel field at 0; records belong to the requested channel.
        assertEquals(1, records[0].channelIndex)
        assertEquals(LocalDateTime.of(2026, 12, 16, 10, 0, 0), records[0].start)
        assertEquals(LocalDateTime.of(2026, 12, 16, 10, 5, 0), records[0].end)
        assertEquals("/idea0/2026-12-16/001/10.00.00-10.05.00[R][@1][0].h264", records[0].remotePath)
        assertEquals(100L * 1024, records[0].sizeKb * 1024)
        assertEquals(32, records[0].startRaw.size)
        assertEquals(32, records[0].endRaw.size)
        assertEquals(1, records[1].channelIndex)
        assertEquals(250L, records[1].sizeKb)
        assertEquals(LocalDateTime.of(2026, 12, 16, 11, 30, 0), records[1].end)
    }

    @Test
    fun `encodes 32 byte DVR time blocks and narrows records to a range`() {
        val time = LocalDateTime.of(2026, 12, 16, 22, 37, 9)
        val raw = XmeyeClient.encodeDvrTime(time)
        assertEquals(32, raw.size)
        val buffer = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(2026, buffer.getInt(0))
        assertEquals(12, buffer.getInt(4))
        assertEquals(16, buffer.getInt(8))
        assertEquals(0, buffer.getInt(12))
        assertEquals(22, buffer.getInt(16))
        assertEquals(37, buffer.getInt(20))
        assertEquals(9, buffer.getInt(24))
        assertEquals(0, buffer.getInt(28))
        val record = XmeyeRecord(
            channelIndex = 0,
            sizeKb = 100,
            remotePath = "/idea0/2026-12-16/001/22.37.09-23.21.13[R][@383f6][0].h264",
            startRaw = raw,
            endRaw = raw,
            start = time,
            end = time.plusMinutes(44),
        )
        val narrowed = XmeyeClient.withRange(record, time.plusMinutes(1), time.plusSeconds(90))
        assertEquals(time.plusMinutes(1), narrowed.start)
        assertEquals(time.plusSeconds(90), narrowed.end)
        assertEquals(38, ByteBuffer.wrap(narrowed.startRaw).order(ByteOrder.LITTLE_ENDIAN).getInt(20))
        assertEquals(39, ByteBuffer.wrap(narrowed.endRaw).order(ByteOrder.LITTLE_ENDIAN).getInt(24))
    }

    @Test
    fun `search status 119 means no files`() {
        val payload = ByteArray(20).also {
            ByteBuffer.wrap(it).order(ByteOrder.LITTLE_ENDIAN).putInt(4, 119)
        }
        assertTrue(XmeyeClient.parseSearchResponse(payload).isEmpty())
    }

    @Test
    fun `download payload has claim and start actions and raw time blocks`() {
        val startRaw = ByteArray(32) { (it + 1).toByte() }
        val endRaw = ByteArray(32) { (it + 50).toByte() }
        val record = XmeyeRecord(
            channelIndex = 0,
            sizeKb = 1234,
            remotePath = "/idea0/2026-12-16/001/10.00.00-10.05.00[R][@1][0].h264",
            startRaw = startRaw,
            endRaw = endRaw,
            start = LocalDateTime.of(2026, 12, 16, 10, 0, 0),
            end = LocalDateTime.of(2026, 12, 16, 10, 5, 0),
        )
        val claim = XmeyeClient.buildDownloadPayload(7, record, action = 7)
        val start = XmeyeClient.buildDownloadPayload(7, record, action = 8)
        assertEquals(200, claim.size)
        assertEquals(200, start.size)
        val claimBuf = ByteBuffer.wrap(claim).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(7, claimBuf.getInt(0))
        assertEquals(7, claimBuf.getInt(12))
        assertEquals(8, ByteBuffer.wrap(start).order(ByteOrder.LITTLE_ENDIAN).getInt(12))
        assertEquals(record.remotePath, String(claim, 20, record.remotePath.length, Charsets.ISO_8859_1))
        assertArrayEquals(startRaw, claim.copyOfRange(128, 160))
        assertArrayEquals(endRaw, claim.copyOfRange(160, 192))
        assertEquals(0, claim[192].toInt())
        assertEquals(0, claim[199].toInt())
    }

    @Test
    fun `record times fall back to path when raw blocks are empty`() {
        val times = XmeyeClient.parseRecordTimes(
            "/idea0/2026-12-16/001/23.50.00-00.10.00[R][@1][0].h264",
            ByteArray(32),
            ByteArray(32),
        )
        assertEquals(LocalDateTime.of(2026, 12, 16, 23, 50, 0), times?.first)
        assertEquals(LocalDateTime.of(2026, 12, 17, 0, 10, 0), times?.second)
    }

    private fun writeRecord(
        payload: ByteArray,
        offset: Int,
        channel: Int,
        path: String,
        sizeKb: Int,
        start: LocalDateTime,
        end: LocalDateTime,
    ) {
        val buffer = ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putInt(offset, channel)
        buffer.putInt(offset + 4, 0)
        buffer.putInt(offset + 8, sizeKb)
        val pathBytes = path.toByteArray(Charsets.UTF_8)
        System.arraycopy(pathBytes, 0, payload, offset + 12, pathBytes.size.coerceAtMost(107))
        writeTime(payload, offset + 120, start)
        writeTime(payload, offset + 152, end)
    }

    private fun writeTime(payload: ByteArray, offset: Int, time: LocalDateTime) {
        val buffer = ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putInt(offset, time.year)
        buffer.putInt(offset + 4, time.monthValue)
        buffer.putInt(offset + 8, time.dayOfMonth)
        buffer.putInt(offset + 12, 0)
        buffer.putInt(offset + 16, time.hour)
        buffer.putInt(offset + 20, time.minute)
        buffer.putInt(offset + 24, time.second)
        buffer.putInt(offset + 28, 0)
    }
}
