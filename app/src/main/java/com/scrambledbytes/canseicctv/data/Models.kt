package com.scrambledbytes.canseicctv.data

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.max

enum class DvrBrand(val label: String, val shortLabel: String, val blurb: String) {
    AUTO("Auto-detect", "Auto", "Detect brand & channels"),
    HIKVISION("Hikvision / ISAPI", "Hikvision", "ISAPI · HiLook · Annke"),
    DAHUA("Dahua / CGI", "Dahua", "CGI · Amcrest · Lorex"),
    XMEYE("Xiongmai / XMeye", "XMeye", "DVRIP · RTSP · recordings"),
    GENERIC("Generic RTSP", "RTSP", "RTSP · optional DVRIP");

    val usesHttpApi: Boolean get() = this == HIKVISION || this == DAHUA || this == AUTO
    val supportsRecordingSearch: Boolean get() = this != AUTO
}

enum class StreamQuality(val label: String, val isSubStream: Boolean) {
    MAIN("Main", false),
    SUB("Sub", true)
}

data class DvrProfile(
    val id: String,
    val name: String,
    val brand: DvrBrand,
    val host: String,
    val httpPort: Int = 80,
    val rtspPort: Int = 554,
    val dvrPort: Int = 34567,
    val username: String = "",
    val password: String = "",
    val channelCount: Int = 4,
    val channelNames: List<String> = emptyList(),
    val livePathTemplate: String = "",
    val model: String = "",
    val isDemo: Boolean = false,
    val createdAt: Long = 0L,
) {
    val channelIndices: List<Int>
        get() = (0 until channelCount.coerceIn(1, 64)).toList()

    fun channelName(index: Int): String =
        channelNames.getOrNull(index)?.takeIf { it.isNotBlank() }
            ?: "Camera ${(index + 1).toString().padStart(2, '0')}"

    val brandLabel: String
        get() = if (isDemo) "Demo mode" else brand.shortLabel

    val supportsRecordingSearch: Boolean
        get() = isDemo || brand.supportsRecordingSearch

    val endpointLabel: String
        get() = if (isDemo) "Local demo" else "$host:$httpPort"

    companion object {
        // XMeye/Xiongmai-compatible RTSP path used when a Generic RTSP profile
        // leaves its live URL template blank. Other cameras can override it.
        const val DEFAULT_GENERIC_TEMPLATE =
            "rtsp://{host}:{rtspPort}/user={user}&password={password}&channel={channel}&stream={stream}.sdp?real_stream"
        const val DEMO_ID = "demo-home-dvr"
    }
}

data class CameraChannel(
    val index: Int,
    val name: String,
) {
    val numberLabel: String get() = "CAM ${(index + 1).toString().padStart(2, '0')}"
}

data class RecordingClip(
    val id: String,
    val channelIndex: Int,
    val start: LocalDateTime,
    val end: LocalDateTime,
    val playbackPath: String? = null,
    val filePath: String? = null,
    /** XMeye / DVRIP binary-protocol recording fields. */
    val dvrPath: String? = null,
    val dvrStartRaw: ByteArray? = null,
    val dvrEndRaw: ByteArray? = null,
    val dvrSizeKb: Long = 0L,
) {
    val isDvrIpClip: Boolean get() = !dvrPath.isNullOrBlank()

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is RecordingClip) return false
        return id == other.id &&
            channelIndex == other.channelIndex &&
            start == other.start &&
            end == other.end &&
            playbackPath == other.playbackPath &&
            filePath == other.filePath &&
            dvrPath == other.dvrPath &&
            dvrSizeKb == other.dvrSizeKb &&
            (dvrStartRaw?.contentEquals(other.dvrStartRaw) ?: (other.dvrStartRaw == null)) &&
            (dvrEndRaw?.contentEquals(other.dvrEndRaw) ?: (other.dvrEndRaw == null))
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + channelIndex
        result = 31 * result + start.hashCode()
        result = 31 * result + end.hashCode()
        result = 31 * result + (playbackPath?.hashCode() ?: 0)
        result = 31 * result + (filePath?.hashCode() ?: 0)
        result = 31 * result + (dvrPath?.hashCode() ?: 0)
        result = 31 * result + dvrSizeKb.hashCode()
        return result
    }
    val duration: Duration get() = Duration.between(start, end).coerceAtLeastSecondsOne()
    val durationSeconds: Long get() = max(1L, Duration.between(start, end).seconds)

    private fun Duration.coerceAtLeastSecondsOne(): Duration =
        if (isNegative || isZero) Duration.ofSeconds(1) else this
}

data class AppPreferences(
    val defaultQuality: StreamQuality = StreamQuality.MAIN,
    val autoRefreshWall: Boolean = true,
)

data class AppSettings(
    val profiles: List<DvrProfile> = emptyList(),
    val activeProfileId: String? = null,
    val preferences: AppPreferences = AppPreferences(),
) {
    val activeProfile: DvrProfile?
        get() = profiles.firstOrNull { it.id == activeProfileId } ?: profiles.firstOrNull()
}

object TimeFormats {
    val HOUR_MINUTE: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    val HOUR_MINUTE_SECOND: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
    val DAY_LABEL: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE")
    val FULL_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, d MMM")
    val MONTH_DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM")

    fun hms(seconds: Long): String {
        val s = max(0L, seconds)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) "%dh %02dm".format(h, m) else "%dm %02ds".format(m, sec)
    }

    fun compactDuration(seconds: Long): String {
        val s = max(0L, seconds)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
    }

    fun minuteOfDay(time: LocalDateTime): Float =
        (time.hour * 60 + time.minute + time.second / 60f)

    fun dateTime(date: LocalDate, minuteOfDay: Float): LocalDateTime {
        val totalSeconds = (minuteOfDay.coerceIn(0f, 24f * 60f - 1f) * 60f).toLong()
        return date.atStartOfDay().plusSeconds(totalSeconds)
    }

    fun minuteLabel(minuteOfDay: Float): String {
        val total = minuteOfDay.coerceIn(0f, 1439.99f).toLong()
        return "%02d:%02d".format(total / 60, total % 60)
    }

    fun deviceZone(): ZoneId = ZoneId.systemDefault()
}
