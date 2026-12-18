package com.scrambledbytes.canseicctv.net

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.InputStream
import java.net.ServerSocket
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

class XmeyeClientNetworkTest {

    @Test
    fun `probe and search work against binary protocol server`() {
        val server = ServerSocket(0)
        val error = AtomicReference<Throwable?>(null)
        val path = "/idea0/2026-12-16/001/10.00.00-10.05.00[R][@1][0].h264"
        val thread = Thread {
            try {
                server.accept().use { control ->
                    val login = readRequestPacket(control.getInputStream())
                    assertEquals(1000, login.type)
                    assertEquals(72, login.payload.size)
                    control.getOutputStream().write(
                        responsePacket(1001, loginResponsePayload(session = 42), sessionId = 42),
                    )
                    control.getOutputStream().flush()

                    val search = readRequestPacket(control.getInputStream())
                    assertEquals(1440, search.type)
                    assertEquals(140, search.payload.size)
                    assertEquals(42, ByteBuffer.wrap(search.payload).order(ByteOrder.LITTLE_ENDIAN).getInt(0))
                    control.getOutputStream().write(
                        responsePacket(1441, searchResponsePayload(path), sessionId = 42),
                    )
                    control.getOutputStream().flush()
                }
            } catch (t: Throwable) {
                error.set(t)
            }
        }.apply { isDaemon = true; start() }

        try {
            val records = XmeyeClient.search(
                "127.0.0.1", server.localPort, "admin", "10machado10",
                channelIndex = 0, date = LocalDate.of(2026, 12, 16),
            )
            assertEquals(1, records.size)
            assertEquals(path, records[0].remotePath)
            assertEquals(LocalDateTime.of(2026, 12, 16, 10, 0, 0), records[0].start)
            assertEquals(LocalDateTime.of(2026, 12, 16, 10, 5, 0), records[0].end)
            thread.join(3000)
            assertTrue(error.get() == null)
        } finally {
            server.close()
        }
    }

    @Test
    fun `download performs dual socket handshake and writes chunks`() {
        val server = ServerSocket(0)
        val error = AtomicReference<Throwable?>(null)
        val seenTypes = CopyOnWriteArrayList<Int>()
        val thread = Thread {
            try {
                server.accept().use { control ->
                    val controlIn = control.getInputStream()
                    val controlOut = control.getOutputStream()
                    val login = readRequestPacket(controlIn)
                    seenTypes += login.type
                    controlOut.write(responsePacket(1001, loginResponsePayload(session = 42), sessionId = 42))
                    controlOut.flush()

                    server.accept().use { data ->
                        val dataIn = data.getInputStream()
                        val dataOut = data.getOutputStream()
                        val claim = readRequestPacket(dataIn)
                        seenTypes += claim.type
                        assertEquals(1424, claim.type)
                        assertEquals(200, claim.payload.size)
                        assertEquals(7, ByteBuffer.wrap(claim.payload).order(ByteOrder.LITTLE_ENDIAN).getInt(12))
                        dataOut.write(responsePacket(1425, ByteArray(24) { if (it == 8) 100 else 0 }, sessionId = 42))
                        dataOut.flush()

                        val start = readRequestPacket(controlIn)
                        seenTypes += start.type
                        assertEquals(1420, start.type)
                        assertEquals(8, ByteBuffer.wrap(start.payload).order(ByteOrder.LITTLE_ENDIAN).getInt(12))
                        controlOut.write(responsePacket(1421, ByteArray(24) { if (it == 8) 100 else 0 }, sessionId = 42))
                        controlOut.flush()

                        val chunk1 = ByteArray(1024) { (it % 251).toByte() }
                        val chunk2 = ByteArray(1024) { ((it + 7) % 251).toByte() }
                        dataOut.write(responsePacket(1426, chunk1, sessionId = 42))
                        dataOut.write(responsePacket(1426, chunk2, sessionId = 42))
                        dataOut.flush()
                        Thread.sleep(1200)
                    }
                }
            } catch (t: Throwable) {
                error.set(t)
            }
        }.apply { isDaemon = true; start() }

        val file = File.createTempFile("xmeye-download", ".h264")
        try {
            val record = XmeyeRecord(
                channelIndex = 0,
                sizeKb = 2,
                remotePath = "/idea0/2026-12-16/001/10.00.00-10.05.00[R][@1][0].h264",
                startRaw = ByteArray(32) { 1 },
                endRaw = ByteArray(32) { 2 },
                start = LocalDateTime.of(2026, 12, 16, 10, 0, 0),
                end = LocalDateTime.of(2026, 12, 16, 10, 5, 0),
            )
            var lastProgress = 0L
            XmeyeClient.download(
                host = "127.0.0.1",
                port = server.localPort,
                username = "admin",
                password = "10machado10",
                record = record,
                destination = file,
                timeoutMs = 4000,
                onProgress = { bytes, _ -> lastProgress = bytes },
            )
            val expected = ByteArray(2048) { i ->
                if (i < 1024) (i % 251).toByte() else ((i - 1024 + 7) % 251).toByte()
            }
            assertArrayEquals(expected, file.readBytes())
            assertEquals(2048L, lastProgress)
            assertTrue(seenTypes.containsAll(listOf(1000, 1424, 1420)))
            thread.join(3000)
            val failure = error.get()
            assertTrue("Server error: $failure", failure == null)
        } finally {
            file.delete()
            server.close()
        }
    }

    @Test
    fun `range download finishes after idle timeout without waiting for file size`() {
        val server = ServerSocket(0)
        val error = AtomicReference<Throwable?>(null)
        val thread = Thread {
            try {
                server.accept().use { control ->
                    val controlIn = control.getInputStream()
                    val controlOut = control.getOutputStream()
                    readRequestPacket(controlIn)
                    controlOut.write(responsePacket(1001, loginResponsePayload(session = 7), sessionId = 7))
                    controlOut.flush()

                    server.accept().use { data ->
                        val dataIn = data.getInputStream()
                        val dataOut = data.getOutputStream()
                        val claim = readRequestPacket(dataIn)
                        assertEquals(1424, claim.type)
                        assertEquals(200, claim.payload.size)
                        dataOut.write(responsePacket(1425, ByteArray(16).also {
                            ByteBuffer.wrap(it).order(ByteOrder.LITTLE_ENDIAN).putInt(4, 100)
                        }, sessionId = 7))
                        dataOut.flush()

                        val start = readRequestPacket(controlIn)
                        assertEquals(1420, start.type)
                        controlOut.write(responsePacket(1421, ByteArray(16).also {
                            ByteBuffer.wrap(it).order(ByteOrder.LITTLE_ENDIAN).putInt(4, 100)
                        }, sessionId = 7))
                        controlOut.flush()

                        // A range response is much shorter than size_kb implies;
                        // the DVR simply goes quiet at the requested end time.
                        val chunk = ByteArray(4096) { (it % 200).toByte() }
                        dataOut.write(responsePacket(1426, chunk, sessionId = 7))
                        dataOut.flush()
                        Thread.sleep(1600)
                    }
                }
            } catch (t: Throwable) {
                error.set(t)
            }
        }.apply { isDaemon = true; start() }

        val file = File.createTempFile("xmeye-range", ".h264")
        try {
            val startTime = LocalDateTime.of(2026, 12, 16, 22, 37, 9)
            val record = XmeyeRecord(
                channelIndex = 0,
                sizeKb = 100_000,
                remotePath = "/idea0/2026-12-16/001/22.37.09-23.21.13[R][@1][0].h264",
                startRaw = XmeyeClient.encodeDvrTime(startTime),
                endRaw = XmeyeClient.encodeDvrTime(startTime.plusSeconds(30)),
                start = startTime,
                end = startTime.plusMinutes(44),
            )
            var lastProgress = 0L
            XmeyeClient.download(
                host = "127.0.0.1",
                port = server.localPort,
                username = "admin",
                password = "123456",
                record = record,
                destination = file,
                timeoutMs = 2000,
                rangeMode = true,
                idleTimeoutMs = 350,
                progressTargetBytes = 8192,
                onProgress = { bytes, _ -> lastProgress = bytes },
            )
            assertEquals(4096, file.length())
            assertEquals(4096L, lastProgress)
            thread.join(3000)
            val failure = error.get()
            assertTrue("Server error: $failure", failure == null)
        } finally {
            file.delete()
            server.close()
        }
    }

    private data class RequestPacket(val type: Int, val payload: ByteArray)

    private fun readRequestPacket(input: InputStream): RequestPacket {
        val header = input.readExact(20)
        val parsed = XmeyeClient.parseHeader(header)
        val payload = if (parsed.payloadLength > 0) input.readExact(parsed.payloadLength) else ByteArray(0)
        return RequestPacket(parsed.type, payload)
    }

    private fun InputStream.readExact(count: Int): ByteArray {
        val out = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = read(out, offset, count - offset)
            if (read < 0) throw java.io.EOFException()
            offset += read
        }
        return out
    }

    private fun loginResponsePayload(session: Int): ByteArray =
        ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(4).putInt(20).putInt(100).putInt(0).putInt(session).putInt(0)
            .array()

    private fun searchResponsePayload(path: String): ByteArray {
        val stride = 184
        val payload = ByteArray(20 + stride + 16)
        val buffer = ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putInt(0, 42)
        buffer.putInt(4, 100)
        buffer.putInt(16, 1)
        val base = 20
        buffer.putInt(base, 0)
        buffer.putInt(base + 4, 0)
        buffer.putInt(base + 8, 100)
        val pathBytes = path.toByteArray(Charsets.UTF_8)
        System.arraycopy(pathBytes, 0, payload, base + 12, pathBytes.size)
        writeTime(payload, base + 120, LocalDateTime.of(2026, 12, 16, 10, 0, 0))
        writeTime(payload, base + 152, LocalDateTime.of(2026, 12, 16, 10, 5, 0))
        return payload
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

    private fun responsePacket(type: Int, payload: ByteArray, sessionId: Int): ByteArray {
        val header = ByteBuffer.allocate(20).order(ByteOrder.LITTLE_ENDIAN)
        header.put(0xFF.toByte())
        header.put(0x01.toByte())
        header.putShort(0)
        header.putInt(sessionId)
        header.putInt(0)
        header.put(0)
        header.put(0)
        header.putShort(type.toShort())
        header.putInt(payload.size)
        return header.array() + payload
    }
}
