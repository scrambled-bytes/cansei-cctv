package com.scrambledbytes.canseicctv.net

import com.scrambledbytes.canseicctv.data.DvrBrand
import com.scrambledbytes.canseicctv.data.DvrProfile
import com.scrambledbytes.canseicctv.data.RecordingClip
import com.scrambledbytes.canseicctv.data.TimeFormats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID

data class ConnectionTestResult(
    val resolvedBrand: DvrBrand,
    val deviceName: String,
    val model: String,
    val channelNames: List<String>,
    val channelCount: Int,
    val supportsPlayback: Boolean,
    val rtspReachable: Boolean?,
    val notes: List<String> = emptyList(),
)

/**
 * High-level DVR client: brand discovery, snapshots and recording search. The
 * actual live and recorded video is pulled by Media3 over RTSP.
 */
class DvrService(
    private val http: DvrHttpClient = DvrHttpClient(),
) {
    private sealed interface ProbeOutcome {
        data class Ok(val result: ConnectionTestResult) : ProbeOutcome
        data object AuthFailed : ProbeOutcome
        data object NotThisBrand : ProbeOutcome
    }

    // ---------------------------------------------------------------------
    // Connection test / discovery
    // ---------------------------------------------------------------------

    suspend fun testConnection(draft: DvrProfile): ConnectionTestResult = withContext(Dispatchers.IO) {
        val profile = draft.copy(host = normalizeHost(draft.host))
        if (profile.host.isBlank()) {
            throw DvrException("Enter the DVR's IP address or hostname.", DvrErrorKind.CONFIG)
        }
        when (profile.brand) {
            DvrBrand.AUTO -> probeAuto(profile)
            DvrBrand.HIKVISION -> when (val outcome = probeHikvision(profile)) {
                is ProbeOutcome.Ok -> outcome.result
                ProbeOutcome.AuthFailed -> throw authFailed(profile)
                ProbeOutcome.NotThisBrand -> throw DvrException(
                    "No Hikvision ISAPI service answered at ${profile.host}:${profile.httpPort}. Check the brand and HTTP port, or use Auto-detect.",
                    DvrErrorKind.NOT_SUPPORTED,
                )
            }
            DvrBrand.DAHUA -> when (val outcome = probeDahua(profile)) {
                is ProbeOutcome.Ok -> outcome.result
                ProbeOutcome.AuthFailed -> throw authFailed(profile)
                ProbeOutcome.NotThisBrand -> throw DvrException(
                    "No Dahua CGI service answered at ${profile.host}:${profile.httpPort}. Check the brand and HTTP port, or use Auto-detect.",
                    DvrErrorKind.NOT_SUPPORTED,
                )
            }
            DvrBrand.XMEYE -> when (val outcome = probeXmeye(profile)) {
                is ProbeOutcome.Ok -> outcome.result
                ProbeOutcome.AuthFailed -> throw authFailed(profile)
                ProbeOutcome.NotThisBrand -> throw DvrException(
                    "No XMeye / DVRIP service answered at ${profile.host}:${profile.dvrPort}. Check the DVRIP port (usually 34567) and that the DVR is on your network.",
                    DvrErrorKind.NOT_SUPPORTED,
                )
            }
            DvrBrand.GENERIC -> probeGeneric(profile)
        }
    }

    private suspend fun probeAuto(profile: DvrProfile): ConnectionTestResult {
        var authFailed = false
        when (val hik = probeHikvision(profile)) {
            is ProbeOutcome.Ok -> return hik.result
            ProbeOutcome.AuthFailed -> authFailed = true
            ProbeOutcome.NotThisBrand -> Unit
        }
        when (val dahua = probeDahua(profile)) {
            is ProbeOutcome.Ok -> return dahua.result
            ProbeOutcome.AuthFailed -> authFailed = true
            ProbeOutcome.NotThisBrand -> Unit
        }
        when (val xmeye = probeXmeye(profile)) {
            is ProbeOutcome.Ok -> return xmeye.result
            ProbeOutcome.AuthFailed -> authFailed = true
            ProbeOutcome.NotThisBrand -> Unit
        }
        if (authFailed) throw authFailed(profile)
        throw DvrException(
            "No Hikvision, Dahua or XMeye/DVRIP service answered at ${profile.host}. Check the ports and that the DVR is on your network — or pick Generic RTSP for a live-only connection.",
            DvrErrorKind.NOT_SUPPORTED,
        )
    }

    private fun authFailed(profile: DvrProfile): DvrException = DvrException(
        "The DVR at ${profile.host} answered, but sign-in failed. Check the username and password.",
        DvrErrorKind.AUTH,
        401,
    )

    private suspend fun probeHikvision(profile: DvrProfile): ProbeOutcome = coroutineScope {
        // Fetch both endpoints together; if the first probe shows this isn't a
        // Hikvision device, the channel request is cancelled.
        val channelsDeferred = async {
            runCatching { http.get(profile, "/ISAPI/Streaming/channels") }.getOrNull()
        }
        val infoResp = try {
            http.get(profile, "/ISAPI/System/deviceInfo")
        } catch (e: DvrException) {
            channelsDeferred.cancel()
            throw e
        }
        if (infoResp.code == 401 || infoResp.code == 403) {
            channelsDeferred.cancel()
            return@coroutineScope ProbeOutcome.AuthFailed
        }
        if (infoResp.code != 200) {
            channelsDeferred.cancel()
            return@coroutineScope ProbeOutcome.NotThisBrand
        }
        val infoText = infoResp.text()
        if (!infoText.contains("DeviceInfo", ignoreCase = true)) {
            channelsDeferred.cancel()
            return@coroutineScope ProbeOutcome.NotThisBrand
        }
        val info = runCatching { DvrXml.parseHikDeviceInfo(infoText) }.getOrNull()
        if (info == null) {
            channelsDeferred.cancel()
            return@coroutineScope ProbeOutcome.NotThisBrand
        }

        var count = profile.channelCount.coerceIn(1, 64)
        var names: List<String> = emptyList()

        val channelsResp = channelsDeferred.await()
        if (channelsResp?.code == 200) {
            val parsed = runCatching { DvrXml.parseHikStreamingChannels(channelsResp.text()) }.getOrNull().orEmpty()
            val mainChannels = parsed.filter { it.id > 0 && it.id % 100 == 1 }
            if (mainChannels.isNotEmpty()) {
                val maxChannel = mainChannels.maxOf { it.id / 100 }.coerceIn(1, 64)
                count = maxChannel
                names = (1..count).map { channelNo ->
                    mainChannels.firstOrNull { it.id / 100 == channelNo }?.name?.takeIf { it.isNotBlank() }
                        ?: "Camera %02d".format(channelNo)
                }
            }
        }
        if (names.isEmpty()) names = List(count) { "Camera %02d".format(it + 1) }

        val rtspReachable = isTcpReachable(profile.host, profile.rtspPort)
        val notes = buildList {
            if (!rtspReachable) {
                add("RTSP port ${profile.rtspPort} didn't answer. Live video may not connect — check the RTSP port.")
            }
        }
        ProbeOutcome.Ok(
            ConnectionTestResult(
                resolvedBrand = DvrBrand.HIKVISION,
                deviceName = info.deviceName,
                model = info.model.ifBlank { info.deviceType },
                channelNames = names,
                channelCount = count,
                supportsPlayback = true,
                rtspReachable = rtspReachable,
                notes = notes,
            ),
        )
    }

    private suspend fun probeDahua(profile: DvrProfile): ProbeOutcome {
        val typeResp = http.get(profile, "/cgi-bin/magicBox.cgi?action=getDeviceType")
        if (typeResp.code == 401 || typeResp.code == 403) return ProbeOutcome.AuthFailed
        if (typeResp.code != 200) return ProbeOutcome.NotThisBrand
        val typeText = typeResp.text()
        val type = DahuaText.parseKeyValues(typeText)["type"]?.trim().orEmpty()
        if (type.isEmpty() && !typeText.contains("type=")) return ProbeOutcome.NotThisBrand

        val machineName: String
        val encodeCount: Int
        val titles: List<String>
        coroutineScope {
            val machineDeferred = async {
                runCatching { http.get(profile, "/cgi-bin/magicBox.cgi?action=getMachineName") }.getOrNull()
            }
            val encodeDeferred = async {
                runCatching { http.get(profile, "/cgi-bin/configManager.cgi?action=getConfig&name=Encode") }.getOrNull()
            }
            val titlesDeferred = async {
                runCatching { http.get(profile, "/cgi-bin/configManager.cgi?action=getConfig&name=ChannelTitle") }.getOrNull()
            }
            machineName = machineDeferred.await()
                ?.takeIf { it.code == 200 }
                ?.let { DahuaText.parseKeyValues(it.text())["machineName"]?.trim() }
                .orEmpty()
            encodeCount = encodeDeferred.await()
                ?.takeIf { it.code == 200 }
                ?.let { DahuaText.tableEntryCount(it.text(), "Encode") }
                ?: 0
            titles = titlesDeferred.await()
                ?.takeIf { it.code == 200 }
                ?.let { DahuaText.parseChannelTitles(it.text()) }
                .orEmpty()
        }

        val count = when {
            encodeCount > 0 -> encodeCount
            titles.isNotEmpty() -> titles.size
            else -> profile.channelCount
        }.coerceIn(1, 64)
        val names = (0 until count).map { index ->
            titles.getOrNull(index)?.takeIf { it.isNotBlank() } ?: "Camera %02d".format(index + 1)
        }

        val rtspReachable = isTcpReachable(profile.host, profile.rtspPort)
        val notes = buildList {
            if (!rtspReachable) {
                add("RTSP port ${profile.rtspPort} didn't answer. Live video may not connect — check the RTSP port.")
            }
        }
        return ProbeOutcome.Ok(
            ConnectionTestResult(
                resolvedBrand = DvrBrand.DAHUA,
                deviceName = machineName.ifBlank { type.ifBlank { "Dahua DVR" } },
                model = type,
                channelNames = names,
                channelCount = count,
                supportsPlayback = true,
                rtspReachable = rtspReachable,
                notes = notes,
            ),
        )
    }

    private suspend fun probeXmeye(profile: DvrProfile): ProbeOutcome {
        val host = normalizeHost(profile.host)
        val info = try {
            XmeyeClient.probe(
                host = host,
                port = profile.dvrPort,
                username = profile.username,
                password = profile.password,
                timeoutMs = 4500,
            )
        } catch (e: DvrException) {
            return when (e.kind) {
                DvrErrorKind.AUTH -> ProbeOutcome.AuthFailed
                else -> ProbeOutcome.NotThisBrand
            }
        } catch (_: Throwable) {
            return ProbeOutcome.NotThisBrand
        }
        val count = info.channelCount.coerceIn(1, 64)
        val names = (0 until count).map { index ->
            profile.channelNames.getOrNull(index)?.takeIf { it.isNotBlank() } ?: "Camera %02d".format(index + 1)
        }
        val rtspReachable = isTcpReachable(host, profile.rtspPort)
        val notes = buildList {
            add("Recorded playback uses the DVR's XMeye binary DVRIP service on port ${profile.dvrPort}.")
            if (!rtspReachable) {
                add("RTSP port ${profile.rtspPort} didn't answer. Live video may not connect — check the RTSP port.")
            }
        }
        return ProbeOutcome.Ok(
            ConnectionTestResult(
                resolvedBrand = DvrBrand.XMEYE,
                deviceName = profile.name.ifBlank { "XMeye DVR" },
                model = "XMeye / DVRIP",
                channelNames = names,
                channelCount = count,
                supportsPlayback = true,
                rtspReachable = rtspReachable,
                notes = notes,
            ),
        )
    }

    private suspend fun probeGeneric(profile: DvrProfile): ConnectionTestResult {
        val reachable = isTcpReachable(profile.host, profile.rtspPort)
        if (!reachable) {
            throw DvrException(
                "RTSP port ${profile.rtspPort} isn't reachable at ${profile.host}. Make sure you're on the same network as the DVR and that the port is correct.",
                DvrErrorKind.UNREACHABLE,
            )
        }
        val count = profile.channelCount.coerceIn(1, 64)
        val names = List(count) { index ->
            profile.channelNames.getOrNull(index)?.takeIf { it.isNotBlank() } ?: "Camera %02d".format(index + 1)
        }
        return ConnectionTestResult(
            resolvedBrand = DvrBrand.GENERIC,
            deviceName = profile.name.ifBlank { "RTSP stream" },
            model = "Generic RTSP",
            channelNames = names,
            channelCount = count,
            supportsPlayback = false,
            rtspReachable = true,
            notes = listOf(
                "RTSP port ${profile.rtspPort} is reachable. Recorded playback will also be attempted over XMeye/DVRIP on port ${profile.dvrPort} when credentials are set.",
            ),
        )
    }

    private fun isTcpReachable(host: String, port: Int, timeoutMs: Int = 1800): Boolean {
        if (port !in 1..65535) return false
        return runCatching {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host.removePrefix("[").removeSuffix("]"), port), timeoutMs)
                true
            }
        }.getOrDefault(false)
    }

    // ---------------------------------------------------------------------
    // Snapshots
    // ---------------------------------------------------------------------

    suspend fun snapshot(profile: DvrProfile, channelIndex: Int, preferSubStream: Boolean = true): ByteArray =
        withContext(Dispatchers.IO) {
            val paths = when (profile.brand) {
                DvrBrand.HIKVISION -> {
                    val channelNo = channelIndex + 1
                    val main = "/ISAPI/Streaming/channels/${channelNo * 100 + 1}/picture"
                    val sub = "/ISAPI/Streaming/channels/${channelNo * 100 + 2}/picture"
                    if (preferSubStream) listOf(sub, main) else listOf(main, sub)
                }
                DvrBrand.DAHUA -> listOf("/cgi-bin/snapshot.cgi?channel=${channelIndex + 1}")
                DvrBrand.XMEYE, DvrBrand.GENERIC, DvrBrand.AUTO -> throw DvrException(
                    "This DVR only provides live RTSP streams, so snapshots aren't available.",
                    DvrErrorKind.NOT_SUPPORTED,
                )
            }
            var lastError: DvrException? = null
            for (path in paths) {
                try {
                    val resp = http.get(profile, path)
                    if (resp.code == 200 && looksLikeJpeg(resp.body)) return@withContext resp.body
                    lastError = when (resp.code) {
                        401, 403 -> DvrException(
                            "The DVR rejected the snapshot request. Check this account's camera permissions.",
                            DvrErrorKind.AUTH,
                            resp.code,
                        )
                        404 -> DvrException("No snapshot available for this channel.", DvrErrorKind.NOT_SUPPORTED, 404)
                        else -> DvrException("Snapshot request failed (HTTP ${resp.code}).", DvrErrorKind.HTTP, resp.code)
                    }
                } catch (e: DvrException) {
                    lastError = e
                    if (e.kind == DvrErrorKind.AUTH) break
                }
            }
            throw lastError ?: DvrException("Snapshot unavailable.", DvrErrorKind.UNKNOWN)
        }

    private fun looksLikeJpeg(bytes: ByteArray): Boolean =
        bytes.size > 256 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()

    // ---------------------------------------------------------------------
    // Recording search
    // ---------------------------------------------------------------------

    suspend fun recordings(profile: DvrProfile, channelIndex: Int, date: LocalDate): List<RecordingClip> =
        withContext(Dispatchers.IO) {
            when (profile.brand) {
                DvrBrand.HIKVISION -> hikRecordings(profile, channelIndex, date)
                DvrBrand.DAHUA -> dahuaRecordings(profile, channelIndex, date)
                DvrBrand.XMEYE -> xmeyeRecordings(profile, channelIndex, date)
                DvrBrand.GENERIC -> {
                    if (profile.username.isBlank()) {
                        throw DvrException(
                            "This RTSP profile has no DVR username/password stored, so recorded playback can't be requested. Edit the DVR and add its credentials.",
                            DvrErrorKind.AUTH,
                        )
                    }
                    xmeyeRecordings(profile, channelIndex, date)
                }
                DvrBrand.AUTO -> throw DvrException(
                    "Run Auto-detect first, then save the DVR profile to load recordings.",
                    DvrErrorKind.NOT_SUPPORTED,
                )
            }
        }

    private fun xmeyeRecordings(profile: DvrProfile, channelIndex: Int, date: LocalDate): List<RecordingClip> {
        val host = normalizeHost(profile.host)
        val records = XmeyeClient.search(
            host = host,
            port = profile.dvrPort,
            username = profile.username,
            password = profile.password,
            channelIndex = channelIndex,
            date = date,
        )
        // Prefer the explicit channel folder in the recording path: this both
        // validates the response and keeps working on firmware that ignores the
        // channel field in the search request.
        val channelDir = "/%03d/".format(channelIndex + 1)
        val byPath = records.filter { it.remotePath.contains(channelDir) }
        val matching = byPath.ifEmpty {
            records.filter { it.channelIndex == channelIndex }
        }
        return matching
            .sortedBy { it.start }
            .map { record ->
                RecordingClip(
                    id = "${record.channelIndex}|${record.remotePath}|${record.start}|${record.end}",
                    channelIndex = channelIndex,
                    start = record.start,
                    end = record.end,
                    dvrPath = record.remotePath,
                    dvrStartRaw = record.startRaw,
                    dvrEndRaw = record.endRaw,
                    dvrSizeKb = record.sizeKb,
                )
            }
    }

    private suspend fun hikRecordings(profile: DvrProfile, channelIndex: Int, date: LocalDate): List<RecordingClip> {
        val zone = TimeFormats.deviceZone()
        val trackId = (channelIndex + 1) * 100 + 1
        val dayStart = date.atStartOfDay()
        val dayEnd = date.plusDays(1).atStartOfDay()
        val startUtc = StreamUrls.hikIsapiUtc(dayStart, zone)
        val endUtc = StreamUrls.hikIsapiUtc(dayEnd.minusSeconds(1), zone)
        val searchId = UUID.randomUUID().toString().uppercase()
        val found = LinkedHashMap<String, RecordingClip>()
        var position = 0
        var pageCount = 0

        while (pageCount < 10) {
            val body = HIK_SEARCH_XML
                .replace("{sid}", searchId)
                .replace("{track}", trackId.toString())
                .replace("{start}", startUtc)
                .replace("{end}", endUtc)
                .replace("{pos}", position.toString())
            val resp = http.post(profile, "/ISAPI/ContentMgmt/search", body, "application/xml; charset=utf-8")
            if (resp.code != 200) throw mapSearchHttpError(resp.code)
            val page = try {
                DvrXml.parseHikSearch(resp.text())
            } catch (e: Exception) {
                throw DvrException(
                    "Couldn't read the recording list returned by the DVR. Its firmware may use a different search format.",
                    DvrErrorKind.PARSE,
                    cause = e,
                )
            }
            page.items.forEach { item ->
                val startLocal = parseHikTimeToLocal(item.startTime, zone) ?: return@forEach
                val endLocal = parseHikTimeToLocal(item.endTime, zone) ?: return@forEach
                if (!endLocal.isAfter(startLocal)) return@forEach
                if (!endLocal.isAfter(dayStart) || !startLocal.isBefore(dayEnd)) return@forEach
                val id = "${item.trackId.ifBlank { trackId.toString() }}|${item.startTime}|${item.endTime}|${item.playbackUri}"
                found.putIfAbsent(
                    id,
                    RecordingClip(
                        id = id,
                        channelIndex = channelIndex,
                        start = startLocal,
                        end = endLocal,
                        playbackPath = StreamUrls.pathAndQueryOf(item.playbackUri),
                    ),
                )
            }
            pageCount += 1
            if (!page.status.equals("MORE", ignoreCase = true)) break
            if (page.items.isEmpty()) break
            position += page.items.size
        }
        return found.values.sortedBy { it.start }
    }

    private suspend fun dahuaRecordings(profile: DvrProfile, channelIndex: Int, date: LocalDate): List<RecordingClip> {
        val createResp = http.get(profile, "/cgi-bin/mediaFileFind.cgi?action=factory.create")
        if (createResp.code != 200) throw mapSearchHttpError(createResp.code)
        val createText = createResp.text()
        val handle = DahuaText.parseKeyValues(createText)["result"]?.trim()?.takeIf { it.matches(Regex("\\d+")) }
            ?: Regex("result=(\\d+)").find(createText)?.groupValues?.get(1)
            ?: throw DvrException(
                "The DVR didn't return a recording search session. Its firmware may not support CGI playback search.",
                DvrErrorKind.NOT_SUPPORTED,
            )
        try {
            val start = date.atStartOfDay().format(DAHUA_TIME)
            val end = date.atTime(23, 59, 59).format(DAHUA_TIME)
            val findPath = "/cgi-bin/mediaFileFind.cgi?action=findFile&object=$handle" +
                "&condition.Channel=${channelIndex + 1}" +
                "&condition.StartTime=${encodeQuery(start)}" +
                "&condition.EndTime=${encodeQuery(end)}"
            val findResp = http.get(profile, findPath)
            if (findResp.code != 200) throw mapSearchHttpError(findResp.code)
            val findText = findResp.text().trim()
            val accepted = findText.equals("OK", true) || findText.lineSequence().any { line ->
                val t = line.trim()
                t.equals("OK", true) || t.equals("result=true", true)
            }
            if (!accepted) {
                throw DvrException(
                    "The DVR rejected the recording search. Make sure this account has playback permission.",
                    DvrErrorKind.SEARCH,
                )
            }

            val clips = LinkedHashMap<String, RecordingClip>()
            var batch = 0
            while (batch < 25) {
                val nextResp = http.get(
                    profile,
                    "/cgi-bin/mediaFileFind.cgi?action=findNextFile&object=$handle&count=100",
                )
                if (nextResp.code != 200) throw mapSearchHttpError(nextResp.code)
                val text = nextResp.text()
                val results = DahuaText.parseIndexedItems(text)
                val count = DahuaText.parseKeyValues(text)["found"]?.toIntOrNull() ?: results.size
                if (count <= 0 || results.isEmpty()) break
                results.forEachIndexed { index, item ->
                    val startLocal = parseDahuaLocal(item["StartTime"]) ?: return@forEachIndexed
                    val endLocal = parseDahuaLocal(item["EndTime"]) ?: return@forEachIndexed
                    if (!endLocal.isAfter(startLocal)) return@forEachIndexed
                    val filePath = item["FilePath"]?.takeIf { it.isNotBlank() }
                    val id = filePath ?: "${channelIndex}|${item["StartTime"]}|${item["EndTime"]}|$batch-$index"
                    clips.putIfAbsent(
                        id,
                        RecordingClip(
                            id = id,
                            channelIndex = channelIndex,
                            start = startLocal,
                            end = endLocal,
                            filePath = filePath,
                        ),
                    )
                }
                batch += 1
                if (results.size < 100) break
            }
            return clips.values.sortedBy { it.start }
        } finally {
            runCatching { http.get(profile, "/cgi-bin/mediaFileFind.cgi?action=close&object=$handle") }
            runCatching { http.get(profile, "/cgi-bin/mediaFileFind.cgi?action=destroy&object=$handle") }
        }
    }

    private fun mapSearchHttpError(code: Int): DvrException = when (code) {
        401, 403 -> DvrException(
            "The DVR refused the recording search (HTTP $code). Use an account with playback/search permission.",
            DvrErrorKind.AUTH,
            code,
        )
        400, 404, 405, 501 -> DvrException(
            "This DVR didn't accept the recording search request (HTTP $code). Its firmware may not support playback search.",
            DvrErrorKind.NOT_SUPPORTED,
            code,
        )
        else -> DvrException("Recording search failed (HTTP $code).", DvrErrorKind.HTTP, code)
    }

    companion object {
        private val DAHUA_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
        private val DAHUA_TIME_MS: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS")

        private const val HIK_SEARCH_XML = """<?xml version="1.0" encoding="UTF-8"?>
<CMSearchDescription>
  <searchID>{sid}</searchID>
  <trackList>
    <trackID>{track}</trackID>
  </trackList>
  <timeSpanList>
    <timeSpan>
      <startTime>{start}</startTime>
      <endTime>{end}</endTime>
    </timeSpan>
  </timeSpanList>
  <maxResults>100</maxResults>
  <searchResultPostion>{pos}</searchResultPostion>
  <metadataList>
    <metadataDescriptor>//recordType.meta.std-cgi.com</metadataDescriptor>
  </metadataList>
</CMSearchDescription>"""

        fun normalizeHost(raw: String): String {
            var value = raw.trim()
            val schemeIndex = value.indexOf("://")
            if (schemeIndex >= 0) value = value.substring(schemeIndex + 3)
            value = value.substringBefore('/').substringBefore('?').substringBefore('#').trim()
            if (value.startsWith("[") && value.endsWith("]")) value = value.substring(1, value.length - 1)
            return value
        }

        fun parseHikTimeToLocal(raw: String?, zone: ZoneId): LocalDateTime? {
            val value = raw?.trim().orEmpty()
            if (value.isEmpty()) return null
            return runCatching {
                Instant.parse(value).atZone(zone).toLocalDateTime()
            }.getOrElse {
                runCatching {
                    OffsetDateTime.parse(value).toInstant().atZone(zone).toLocalDateTime()
                }.getOrElse {
                    runCatching {
                        LocalDateTime.parse(value).atZone(ZoneOffset.UTC).withZoneSameInstant(zone).toLocalDateTime()
                    }.getOrNull()
                }
            }
        }

        fun parseDahuaLocal(raw: String?): LocalDateTime? {
            val value = raw?.trim()?.replace('/', '-').orEmpty()
            if (value.isEmpty()) return null
            return runCatching { LocalDateTime.parse(value, DAHUA_TIME) }.getOrElse {
                runCatching { LocalDateTime.parse(value, DAHUA_TIME_MS) }.getOrElse {
                    runCatching { OffsetDateTime.parse(value).toLocalDateTime() }.getOrNull()
                }
            }
        }

        fun encodeQuery(value: String): String =
            URLEncoder.encode(value, "UTF-8").replace("+", "%20")
    }
}
