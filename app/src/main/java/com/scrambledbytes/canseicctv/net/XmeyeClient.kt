package com.scrambledbytes.canseicctv.net

import java.io.EOFException
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.atomic.AtomicBoolean

/** One recording returned by the DVRIP binary file search (type 1440 / 1441). */
data class XmeyeRecord(
    val channelIndex: Int,
    val sizeKb: Long,
    val remotePath: String,
    val startRaw: ByteArray,
    val endRaw: ByteArray,
    val start: LocalDateTime,
    val end: LocalDateTime,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is XmeyeRecord) return false
        return channelIndex == other.channelIndex &&
            sizeKb == other.sizeKb &&
            remotePath == other.remotePath &&
            start == other.start &&
            end == other.end &&
            startRaw.contentEquals(other.startRaw) &&
            endRaw.contentEquals(other.endRaw)
    }

    override fun hashCode(): Int {
        var result = channelIndex
        result = 31 * result + sizeKb.hashCode()
        result = 31 * result + remotePath.hashCode()
        result = 31 * result + start.hashCode()
        result = 31 * result + end.hashCode()
        return result
    }
}

data class XmeyeLoginInfo(
    val sessionId: Int,
    val channelCount: Int,
    val aliveIntervalSeconds: Int,
)

/** 20-byte NetSDK header + binary payload. */
data class XmeyePacket(
    val magic: Int,
    val version: Int,
    val sessionId: Int,
    val sequence: Int,
    val type: Int,
    val payload: ByteArray,
)

data class XmeyeHeader(
    val magic: Int,
    val version: Int,
    val sessionId: Int,
    val sequence: Int,
    val type: Int,
    val payloadLength: Int,
)

/**
 * Clean-room Kotlin implementation of the Xiongmai / XMeye / Sofia binary
 * protocol on TCP 34567 (the same protocol used by the old ActiveX web plugin).
 *
 * This is the binary variant of DVRIP: JSON logins are rejected with code 205
 * on these recorders, while the 72-byte binary login succeeds. File search uses
 * type 1440/1441 and recording download uses a two-socket handshake
 * (claim 1424 on the data socket, start 1420 on the control socket, then 1426
 * chunks carrying raw Annex-B H.264).
 */
object XmeyeClient {
    const val DEFAULT_PORT = 34567

    const val MAGIC_REQUEST = 0xFF
    const val MAGIC_RESPONSE = 0xFF
    const val VERSION_REQUEST = 0x00
    const val VERSION_RESPONSE = 0x01

    const val TYPE_LOGIN_REQ = 1000
    const val TYPE_LOGIN_RESP = 1001
    const val TYPE_KEEPALIVE_REQ = 1006
    const val TYPE_KEEPALIVE_RESP = 1007
    const val TYPE_SEARCH_REQ = 1440
    const val TYPE_SEARCH_RESP = 1441
    const val TYPE_CLAIM_REQ = 1424
    const val TYPE_CLAIM_RESP = 1425
    const val TYPE_DOWNLOAD_REQ = 1420
    const val TYPE_DOWNLOAD_RESP = 1421
    const val TYPE_DATA_CHUNK = 1426

    const val RET_SUCCESS = 100
    const val RET_NO_PERMISSION = 107
    const val RET_NO_FILES = 119
    const val RET_PASSWORD_ERROR = 203
    const val RET_LOGIN_FORMAT_ERROR = 205
    const val RET_NOT_SUPPORTED = 512

    private const val HEADER_SIZE = 20
    private const val MAX_CONTROL_PAYLOAD = 16 * 1024 * 1024
    private const val MAX_MEDIA_PAYLOAD = 1024 * 1024

    private const val SEARCH_PAYLOAD_SIZE = 140
    private const val DOWNLOAD_PAYLOAD_SIZE = 200
    private const val RECORD_SIZE = 184

    private val SEARCH_TEMPLATE: ByteArray = hex(
        "c7000000000000000000000000000000683236340000000000000000000000000000000000000000" +
            "2a00000000000000000000000000000000000000000000000000000000000000ffff0000" +
            "ea0700000a0000000d0000000000000000000000000000000000000000000000" +
            "ea0700000a0000000d00000000000000170000003b0000003b00000000000000",
    )

    /** Sofia hash: MD5(password) folded pairwise into 8 base62 characters. */
    fun sofiaHash(password: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(password.toByteArray(StandardCharsets.UTF_8))
        val alphabet = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz"
        return buildString(8) {
            for (i in 0 until 8) {
                val a = digest[i * 2].toInt() and 0xFF
                val b = digest[i * 2 + 1].toInt() and 0xFF
                append(alphabet[(a + b) % 62])
            }
        }
    }

    fun buildHeader(type: Int, payloadLength: Int, sessionId: Int = 0, sequence: Int = 0): ByteArray {
        val buffer = ByteBuffer.allocate(HEADER_SIZE).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put(MAGIC_REQUEST.toByte())
        buffer.put(VERSION_REQUEST.toByte())
        buffer.putShort(0)
        buffer.putInt(sessionId)
        buffer.putInt(sequence)
        buffer.put(0)
        buffer.put(0)
        buffer.putShort(type.toShort())
        buffer.putInt(payloadLength)
        return buffer.array()
    }

    fun pack(type: Int, payload: ByteArray, sessionId: Int = 0, sequence: Int = 0): ByteArray =
        buildHeader(type, payload.size, sessionId, sequence) + payload

    fun parseHeader(bytes: ByteArray): XmeyeHeader {
        require(bytes.size >= HEADER_SIZE) { "Packet header too short" }
        val buffer = ByteBuffer.wrap(bytes, 0, HEADER_SIZE).order(ByteOrder.LITTLE_ENDIAN)
        val magic = buffer.get().toInt() and 0xFF
        val version = buffer.get().toInt() and 0xFF
        buffer.short // reserved
        val sessionId = buffer.int
        val sequence = buffer.int
        buffer.get() // flag0
        buffer.get() // flag1
        val type = buffer.short.toInt() and 0xFFFF
        val length = buffer.int
        return XmeyeHeader(magic, version, sessionId, sequence, type, length)
    }

    fun buildLoginPayload(username: String, password: String): ByteArray {
        val payload = ByteArray(72)
        val userBytes = username.toByteArray(StandardCharsets.UTF_8)
        val hashBytes = sofiaHash(password).toByteArray(StandardCharsets.US_ASCII)
        copyIntoFixed(userBytes, payload, 0, 32)
        copyIntoFixed(hashBytes, payload, 32, 32)
        val buffer = ByteBuffer.wrap(payload, 64, 8).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putInt(1) // login type
        buffer.putInt(2) // client type (web / PC); accepted by XMeye firmware
        return payload
    }

    fun parseLoginResponse(payload: ByteArray, headerSessionId: Int = 0): XmeyeLoginInfo {
        if (payload.size < 24) {
            throw DvrException("The DVR sent a short XMeye login response.", DvrErrorKind.PARSE)
        }
        val buffer = ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN)
        val channelCount = buffer.getInt(0).takeIf { it in 1..256 } ?: 4
        val aliveInterval = buffer.getInt(4).takeIf { it in 1..600 } ?: 20
        val status = buffer.getInt(8)
        val bodySession = buffer.getInt(16)
        if (status != RET_SUCCESS) throw xmeyeStatusException(status, "login")
        val sessionId = bodySession.takeIf { it != 0 } ?: headerSessionId
        if (sessionId == 0) throw DvrException("The DVR didn't return an XMeye session ID.", DvrErrorKind.PARSE)
        return XmeyeLoginInfo(sessionId, channelCount, aliveInterval)
    }

    fun buildSearchPayload(sessionId: Int, channelIndex: Int, date: LocalDate): ByteArray {
        val payload = SEARCH_TEMPLATE.copyOf(SEARCH_PAYLOAD_SIZE)
        val buffer = ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putInt(0, sessionId)
        buffer.putInt(4, 0)
        // The 12-byte request prefix is [session, 0, 0]; the channel index is
        // the first field of the 128-byte search struct (wire offset 12).
        buffer.putInt(12, channelIndex)
        // Time blocks are 8 ints: year, month, day, reserved, hour, min, sec, reserved.
        // Start of day: 00:00:00
        buffer.putInt(76, date.year)
        buffer.putInt(80, date.monthValue)
        buffer.putInt(84, date.dayOfMonth)
        buffer.putInt(88, 0)
        buffer.putInt(92, 0)
        buffer.putInt(96, 0)
        buffer.putInt(100, 0)
        buffer.putInt(104, 0)
        // End of day: 23:59:59
        buffer.putInt(108, date.year)
        buffer.putInt(112, date.monthValue)
        buffer.putInt(116, date.dayOfMonth)
        buffer.putInt(120, 0)
        buffer.putInt(124, 23)
        buffer.putInt(128, 59)
        buffer.putInt(132, 59)
        buffer.putInt(136, 0)
        return payload
    }

    fun encodeDvrTime(time: LocalDateTime): ByteArray {
        val out = ByteArray(32)
        val buffer = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putInt(0, time.year)
        buffer.putInt(4, time.monthValue)
        buffer.putInt(8, time.dayOfMonth)
        buffer.putInt(12, 0)
        buffer.putInt(16, time.hour)
        buffer.putInt(20, time.minute)
        buffer.putInt(24, time.second)
        buffer.putInt(28, 0)
        return out
    }

    /** Returns a copy of [record] with the raw start/end blocks narrowed to a sub-range. */
    fun withRange(record: XmeyeRecord, rangeStart: LocalDateTime, rangeEnd: LocalDateTime): XmeyeRecord =
        record.copy(
            startRaw = encodeDvrTime(rangeStart),
            endRaw = encodeDvrTime(rangeEnd),
            start = rangeStart,
            end = rangeEnd,
        )

    fun parseSearchResponse(payload: ByteArray, channelIndex: Int = 0): List<XmeyeRecord> {
        if (payload.size < 20) {
            throw DvrException("The DVR sent a short XMeye search response.", DvrErrorKind.PARSE)
        }
        val buffer = ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN)
        val status = buffer.getInt(4)
        if (status == RET_NO_FILES) return emptyList()
        if (status != RET_SUCCESS) throw xmeyeStatusException(status, "recording search")
        val count = buffer.getInt(16)
        if (count <= 0) return emptyList()
        // Wire layout (verified against XMeye 1.02 firmware):
        //   header: session(4), status(4), reserved(8), file_count(4) = 20 bytes
        //   records: 184 bytes each starting at offset 20
        //     +0   channel (4; firmware often leaves this 0)
        //     +4   reserved (4)
        //     +8   file_size_kb (4)
        //     +12  remote_path (108)
        //     +120 start time block (32: y,m,d,?,h,m,s,?)
        //     +152 end time block   (32: y,m,d,?,h,m,s,?)
        val records = ArrayList<XmeyeRecord>(count.coerceAtMost(1024))
        for (i in 0 until count.coerceAtMost(4096)) {
            val base = 20 + i * RECORD_SIZE
            if (base + RECORD_SIZE > payload.size) break
            val sizeKb = buffer.getInt(base + 8).toLong() and 0xFFFFFFFFL
            val pathBytes = payload.copyOfRange(base + 12, base + 120)
            val path = String(pathBytes, StandardCharsets.UTF_8).substringBefore('\u0000').trim()
            if (path.isEmpty()) continue
            val startRaw = payload.copyOfRange(base + 120, base + 152)
            val endRaw = payload.copyOfRange(base + 152, base + 184)
            val times = parseRecordTimes(path, startRaw, endRaw) ?: continue
            records += XmeyeRecord(
                channelIndex = channelIndex,
                sizeKb = sizeKb,
                remotePath = path,
                startRaw = startRaw,
                endRaw = endRaw,
                start = times.first,
                end = times.second,
            )
        }
        return records
    }

    fun parseRecordTimes(path: String, startRaw: ByteArray, endRaw: ByteArray): Pair<LocalDateTime, LocalDateTime>? {
        val startRawTime = parseRawDvrTime(startRaw)
        val endRawTime = parseRawDvrTime(endRaw)
        if (startRawTime != null && endRawTime != null && !endRawTime.isBefore(startRawTime)) {
            return startRawTime to endRawTime
        }
        // Fall back to the date/time encoded in the path:
        // /idea0/YYYY-MM-DD/001/HH.MM.SS-HH.MM.SS[...].h264
        val match = PATH_TIME_REGEX.find(path) ?: return null
        return runCatching {
            val date = LocalDate.of(
                match.groupValues[1].toInt(),
                match.groupValues[2].toInt(),
                match.groupValues[3].toInt(),
            )
            val start = date.atTime(
                match.groupValues[4].toInt(),
                match.groupValues[5].toInt(),
                match.groupValues[6].toInt(),
            )
            var end = date.atTime(
                match.groupValues[7].toInt(),
                match.groupValues[8].toInt(),
                match.groupValues[9].toInt(),
            )
            if (end.isBefore(start)) end = end.plusDays(1)
            start to end
        }.getOrNull()
    }

    private fun parseRawDvrTime(raw: ByteArray): LocalDateTime? {
        if (raw.size < 24) return null
        val buffer = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
        val y = buffer.getInt(0)
        val mo = buffer.getInt(4)
        val d = buffer.getInt(8)
        // 32-byte XMeye time blocks are [year, month, day, ?, hour, minute, second, ?].
        // Older 24-byte variants (and tests) store hour/min/sec at offsets 12/16/20.
        val hourOffset = if (raw.size >= 32) 16 else 12
        val h = buffer.getInt(hourOffset)
        val mi = buffer.getInt(hourOffset + 4)
        val s = buffer.getInt(hourOffset + 8)
        if (y !in 2000..2099 || mo !in 1..12 || d !in 1..31 || h !in 0..23 || mi !in 0..59 || s !in 0..60) {
            return null
        }
        return runCatching { LocalDateTime.of(y, mo, d, h, mi, s.coerceAtMost(59)) }.getOrNull()
    }

    fun buildDownloadPayload(
        sessionId: Int,
        record: XmeyeRecord,
        action: Int,
    ): ByteArray {
        val payload = ByteArray(DOWNLOAD_PAYLOAD_SIZE)
        val buffer = ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putInt(0, sessionId)
        buffer.putInt(4, 0)
        buffer.putInt(8, 0)
        buffer.putInt(12, action) // 7 = claim, 8 = download start
        buffer.putInt(16, 0)
        val pathBytes = record.remotePath.toByteArray(StandardCharsets.ISO_8859_1)
        val pathLen = pathBytes.size.coerceAtMost(108)
        System.arraycopy(pathBytes, 0, payload, 20, pathLen)
        val start = record.startRaw
        val end = record.endRaw
        System.arraycopy(start, 0, payload, 128, minOf(32, start.size))
        System.arraycopy(end, 0, payload, 160, minOf(32, end.size))
        // 192..199 are flags/padding and remain zero
        return payload
    }

    fun keepAlivePayload(sessionId: Int): ByteArray {
        val payload = ByteArray(16)
        ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN).putInt(0, sessionId)
        return payload
    }

    fun xmeyeStatusException(status: Int, action: String): DvrException = when (status) {
        RET_PASSWORD_ERROR -> DvrException(
            "The DVR rejected the password for $action. Check the DVR username and password.",
            DvrErrorKind.AUTH,
            status,
        )
        RET_LOGIN_FORMAT_ERROR -> DvrException(
            "The DVR rejected the XMeye $action format (error 205). The account may be locked, or the firmware may use a different DVRIP dialect.",
            DvrErrorKind.AUTH,
            status,
        )
        RET_NO_PERMISSION -> DvrException(
            "This DVR account doesn't have permission for $action.",
            DvrErrorKind.AUTH,
            status,
        )
        RET_NOT_SUPPORTED -> DvrException(
            "This DVR firmware doesn't support $action (error $status).",
            DvrErrorKind.NOT_SUPPORTED,
            status,
        )
        else -> DvrException(
            "The DVR rejected $action (XMeye status $status).",
            DvrErrorKind.UNKNOWN,
            status,
        )
    }

    // ------------------------------------------------------------------
    // High-level operations
    // ------------------------------------------------------------------

    fun probe(host: String, port: Int, username: String, password: String, timeoutMs: Int = 5000): XmeyeLoginInfo {
        val session = XmeyeControlSession(host, port, timeoutMs)
        return try {
            session.connectAndLogin(username, password)
        } finally {
            session.close()
        }
    }

    fun search(
        host: String,
        port: Int,
        username: String,
        password: String,
        channelIndex: Int,
        date: LocalDate,
        timeoutMs: Int = 6000,
    ): List<XmeyeRecord> {
        val session = XmeyeControlSession(host, port, timeoutMs)
        return try {
            session.connectAndLogin(username, password)
            session.search(channelIndex, date)
        } finally {
            session.close()
        }
    }

    /**
     * Downloads a recording to [destination] as raw H.264 Annex-B data.
     * [onProgress] receives (bytesDownloaded, expectedBytes-or-null). Returns true
     * when the transfer completes; throws DvrException for protocol/network errors.
     */
    fun download(
        host: String,
        port: Int,
        username: String,
        password: String,
        record: XmeyeRecord,
        destination: File,
        timeoutMs: Int = 15_000,
        rangeMode: Boolean = false,
        idleTimeoutMs: Int = 3500,
        progressTargetBytes: Long? = null,
        onProgress: (Long, Long?) -> Unit = { _, _ -> },
        isCancelled: () -> Boolean = { false },
    ) {
        // Full-file downloads know their exact size from the search response.
        // Time-range downloads don't: the DVR simply stops sending chunks at
        // the requested end time, so rangeMode finishes after a quiet socket.
        val expectedBytes = when {
            progressTargetBytes != null && progressTargetBytes > 0L -> progressTargetBytes
            !rangeMode && record.sizeKb > 0 -> record.sizeKb * 1024L
            else -> null
        }
        val control = XmeyeControlSession(host, port, timeoutMs)
        var dataSocket: Socket? = null
        try {
            control.connectAndLogin(username, password)

            // 1. Claim the download slot on a second TCP connection.
            val data = Socket()
            dataSocket = data
            data.connect(InetSocketAddress(host, port), timeoutMs)
            data.soTimeout = timeoutMs
            val dataIn = data.getInputStream()
            val dataOut = data.getOutputStream()
            val claim = buildDownloadPayload(control.sessionId, record, action = 7)
            dataOut.write(pack(TYPE_CLAIM_REQ, claim, control.sessionId, 0))
            dataOut.flush()
            val claimResponse = readPacket(dataIn, MAX_CONTROL_PAYLOAD)
            if (claimResponse.type != TYPE_CLAIM_RESP) {
                throw DvrException("The DVR didn't accept the playback claim (packet ${claimResponse.type}).", DvrErrorKind.PARSE)
            }

            // 2. Start the download on the control socket.
            val start = buildDownloadPayload(control.sessionId, record, action = 8)
            val startResponse = control.sendAndReceive(TYPE_DOWNLOAD_REQ, start, sequence = 2, waitForResponse = true)
            if (startResponse != null && startResponse.type != TYPE_DOWNLOAD_RESP) {
                throw DvrException(
                    "The DVR didn't start the recording playback (packet ${startResponse.type}).",
                    DvrErrorKind.PARSE,
                )
            }

            // 3. Keep the control session alive while chunks arrive.
            val stopKeepAlive = AtomicBoolean(false)
            val keepAliveFailed = AtomicBoolean(false)
            val keepAliveThread = Thread {
                var seq = 100
                while (!stopKeepAlive.get()) {
                    try {
                        Thread.sleep(2000)
                    } catch (_: InterruptedException) {
                        break
                    }
                    if (stopKeepAlive.get()) break
                    try {
                        control.sendAndReceive(TYPE_KEEPALIVE_REQ, keepAlivePayload(control.sessionId), sequence = seq++, waitForResponse = true)
                    } catch (_: Throwable) {
                        keepAliveFailed.set(true)
                        break
                    }
                }
            }.apply {
                isDaemon = true
                name = "xmeye-keepalive"
                start()
            }

            destination.parentFile?.mkdirs()
            var total = 0L
            try {
                FileOutputStream(destination, false).use { output ->
                    while (true) {
                        if (isCancelled()) throw DvrException("Playback download cancelled.", DvrErrorKind.UNKNOWN)
                        if (!rangeMode && expectedBytes != null && total >= expectedBytes) break
                        val packet = try {
                            readPacket(dataIn, MAX_MEDIA_PAYLOAD)
                        } catch (e: EOFException) {
                            break
                        } catch (e: SocketTimeoutException) {
                            // Range windows end when the DVR stops sending at the
                            // requested end time (it keeps the connection open).
                            if (rangeMode && total > 0L) break
                            // The DVR can report a file size rounded up to a whole KB.
                            // If we already have all but the last couple of KB, treat
                            // the quiet socket as end-of-file.
                            if (total > 0 && expectedBytes != null && total >= expectedBytes - 2048) break
                            if (total > 0 && keepAliveFailed.get()) break
                            if (rangeMode) {
                                throw DvrException(
                                    "The DVR accepted the playback request but sent no video data.",
                                    DvrErrorKind.TIMEOUT,
                                    cause = e,
                                )
                            }
                            throw DvrException(
                                "The DVR stopped sending recording data. Another playback may still be open on the recorder; wait a minute and try again.",
                                DvrErrorKind.TIMEOUT,
                                cause = e,
                            )
                        }
                        if (packet.type != TYPE_DATA_CHUNK) {
                            // Some firmware sends a final/EOF status packet after the last chunk.
                            break
                        }
                        if (packet.payload.isEmpty()) break
                        output.write(packet.payload)
                        total += packet.payload.size
                        onProgress(total, expectedBytes)
                        if (rangeMode) {
                            // Once data is flowing, a quiet socket means the range is complete.
                            runCatching { data.soTimeout = idleTimeoutMs }
                        }
                    }
                    output.flush()
                }
            } finally {
                stopKeepAlive.set(true)
                keepAliveThread.interrupt()
                runCatching { keepAliveThread.join(1200) }
            }
            if (total == 0L) {
                throw DvrException("The DVR accepted the playback request but sent no video data.", DvrErrorKind.SEARCH)
            }
        } catch (e: DvrException) {
            throw e
        } catch (e: SocketTimeoutException) {
            throw DvrException(
                "The DVR timed out while opening the recording.",
                DvrErrorKind.TIMEOUT,
                cause = e,
            )
        } catch (e: Exception) {
            throw DvrException(
                "Couldn't download the recording from the DVR: ${e.message ?: e.javaClass.simpleName}",
                DvrErrorKind.UNKNOWN,
                cause = e,
            )
        } finally {
            runCatching { dataSocket?.close() }
            runCatching { control.close() }
        }
    }

    // ------------------------------------------------------------------
    // Control connection
    // ------------------------------------------------------------------

    private class XmeyeControlSession(
        private val host: String,
        private val port: Int,
        private val timeoutMs: Int,
    ) {
        private var socket: Socket? = null
        private var input: InputStream? = null
        private var output: OutputStream? = null
        private val lock = Any()
        private var sequence = 0

        var sessionId: Int = 0
            private set
        var loginInfo: XmeyeLoginInfo? = null
            private set

        fun connectAndLogin(username: String, password: String): XmeyeLoginInfo {
            synchronized(lock) {
                val s = Socket()
                socket = s
                try {
                    s.connect(InetSocketAddress(host, port), timeoutMs)
                    s.soTimeout = timeoutMs
                    s.tcpNoDelay = true
                    input = s.getInputStream()
                    output = s.getOutputStream()
                    val payload = buildLoginPayload(username, password)
                    val response = requestLocked(TYPE_LOGIN_REQ, payload, sessionId = 0, sequence = 0)
                    if (response.type != TYPE_LOGIN_RESP) {
                        throw DvrException(
                            "The service on $host:$port answered, but not like an XMeye DVR (packet ${response.type}). Check the DVRIP port.",
                            DvrErrorKind.NOT_SUPPORTED,
                        )
                    }
                    val info = parseLoginResponse(response.payload, response.sessionId)
                    loginInfo = info
                    sessionId = info.sessionId
                    return info
                } catch (e: DvrException) {
                    throw e
                } catch (e: SocketTimeoutException) {
                    throw DvrException(
                        "The DVR at $host:$port didn't answer the XMeye login. Check that it's powered on and the DVRIP port is $port.",
                        DvrErrorKind.TIMEOUT,
                        cause = e,
                    )
                } catch (e: Exception) {
                    throw DvrException(
                        "Couldn't connect to the DVR's XMeye service at $host:$port. Check the address, DVRIP port and that the DVR is on your network.",
                        DvrErrorKind.UNREACHABLE,
                        cause = e,
                    )
                }
            }
        }

        fun search(channelIndex: Int, date: LocalDate): List<XmeyeRecord> {
            synchronized(lock) {
                val payload = buildSearchPayload(sessionId, channelIndex, date)
                val response = requestLocked(TYPE_SEARCH_REQ, payload, sessionId, sequence = nextSequenceLocked())
                if (response.type != TYPE_SEARCH_RESP) {
                    throw DvrException("The DVR sent an unexpected search response (packet ${response.type}).", DvrErrorKind.PARSE)
                }
                return parseSearchResponse(response.payload, channelIndex)
            }
        }

        fun sendAndReceive(
            type: Int,
            payload: ByteArray,
            sequence: Int? = null,
            waitForResponse: Boolean = true,
        ): XmeyePacket? {
            synchronized(lock) {
                return requestLocked(type, payload, sessionId, sequence ?: nextSequenceLocked(), waitForResponse)
            }
        }

        private fun nextSequenceLocked(): Int {
            sequence = (sequence + 1) and 0x7FFFFFFF
            return sequence
        }

        private fun requestLocked(
            type: Int,
            payload: ByteArray,
            sessionId: Int,
            sequence: Int,
            waitForResponse: Boolean = true,
        ): XmeyePacket {
            val out = output ?: throw DvrException("Not connected to the DVR.", DvrErrorKind.UNREACHABLE)
            val inp = input ?: throw DvrException("Not connected to the DVR.", DvrErrorKind.UNREACHABLE)
            out.write(pack(type, payload, sessionId, sequence))
            out.flush()
            if (!waitForResponse) {
                return XmeyePacket(MAGIC_RESPONSE, VERSION_RESPONSE, sessionId, sequence, 0, byteArrayOf())
            }
            return readPacket(inp, MAX_CONTROL_PAYLOAD)
        }

        fun close() {
            synchronized(lock) {
                runCatching { input?.close() }
                runCatching { output?.close() }
                runCatching { socket?.close() }
                input = null
                output = null
                socket = null
            }
        }
    }

    // ------------------------------------------------------------------
    // Framing helpers
    // ------------------------------------------------------------------

    private fun readPacket(input: InputStream, maxPayload: Int): XmeyePacket {
        val header = readExact(input, HEADER_SIZE)
        val buffer = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        val magic = buffer.get().toInt() and 0xFF
        if (magic != MAGIC_RESPONSE) {
            throw DvrException("Unexpected XMeye packet header (0x%02X).".format(magic), DvrErrorKind.PARSE)
        }
        val version = buffer.get().toInt() and 0xFF
        buffer.short // reserved
        val sessionId = buffer.int
        val sequence = buffer.int
        buffer.get() // flag0
        buffer.get() // flag1
        val type = buffer.short.toInt() and 0xFFFF
        val length = buffer.int
        if (length < 0 || length > maxPayload) {
            throw DvrException("The DVR sent an invalid XMeye packet length ($length).", DvrErrorKind.PARSE)
        }
        val payload = if (length == 0) byteArrayOf() else readExact(input, length)
        return XmeyePacket(magic, version, sessionId, sequence, type, payload)
    }

    private fun readExact(input: InputStream, count: Int): ByteArray {
        val out = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = input.read(out, offset, count - offset)
            if (read < 0) throw EOFException("Connection closed by DVR")
            offset += read
        }
        return out
    }

    private fun copyIntoFixed(source: ByteArray, destination: ByteArray, offset: Int, length: Int) {
        val count = minOf(source.size, length - 1)
        if (count > 0) System.arraycopy(source, 0, destination, offset, count)
    }

    private fun hex(value: String): ByteArray {
        val clean = value.replace(Regex("\\s+"), "")
        require(clean.length % 2 == 0)
        return ByteArray(clean.length / 2) { index ->
            clean.substring(index * 2, index * 2 + 2).toInt(16).toByte()
        }
    }

    private val PATH_TIME_REGEX = Regex(
        """(\d{4})-(\d{2})-(\d{2})/[^/]+/(\d{2})\.(\d{2})\.(\d{2})-(\d{2})\.(\d{2})\.(\d{2})""",
    )
}
