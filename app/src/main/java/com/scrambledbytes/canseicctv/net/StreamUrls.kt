package com.scrambledbytes.canseicctv.net

import com.scrambledbytes.canseicctv.data.DvrBrand
import com.scrambledbytes.canseicctv.data.DvrProfile
import com.scrambledbytes.canseicctv.data.StreamQuality
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Builds live and playback RTSP URLs for every supported DVR family. Kept free of
 * Android imports so URL rules can be unit tested.
 */
object StreamUrls {

    private val HIK_COMPACT_UTC: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")
    private val DAHUA_PLAYBACK: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy_MM_dd_HH_mm_ss")

    fun hostForUri(rawHost: String): String {
        val stripped = rawHost.trim().removePrefix("[").removeSuffix("]")
        return if (stripped.contains(':')) "[$stripped]" else stripped
    }

    /** RFC 3986 percent-encoding for URI user-info. */
    fun percentEncode(value: String): String = buildString {
        for (byte in value.toByteArray(Charsets.UTF_8)) {
            val c = byte.toInt() and 0xFF
            val unreserved = (c in 'A'.code..'Z'.code) || (c in 'a'.code..'z'.code) ||
                (c in '0'.code..'9'.code) || c == '-'.code || c == '.'.code || c == '_'.code || c == '~'.code
            if (unreserved) append(c.toChar()) else append("%%%02X".format(c))
        }
    }

    fun authority(profile: DvrProfile): String {
        val host = hostForUri(profile.host)
        return if (profile.username.isNotEmpty()) {
            "${percentEncode(profile.username)}:${percentEncode(profile.password)}@$host:${profile.rtspPort}"
        } else {
            "$host:${profile.rtspPort}"
        }
    }

    fun liveUrl(profile: DvrProfile, channelIndex: Int, quality: StreamQuality): String {
        val base = "rtsp://${authority(profile)}"
        return when (profile.brand) {
            DvrBrand.HIKVISION -> {
                val streamId = (channelIndex + 1) * 100 + if (quality.isSubStream) 2 else 1
                "$base/Streaming/Channels/$streamId"
            }
            DvrBrand.DAHUA -> {
                val subtype = if (quality.isSubStream) 1 else 0
                "$base/cam/realmonitor?channel=${channelIndex + 1}&subtype=$subtype"
            }
            DvrBrand.XMEYE -> {
                if (profile.livePathTemplate.isNotBlank()) {
                    genericUrl(profile, channelIndex, quality)
                } else {
                    xmeyeLiveUrl(profile, channelIndex, quality)
                }
            }
            DvrBrand.GENERIC, DvrBrand.AUTO -> genericUrl(profile, channelIndex, quality)
        }
    }

    /**
     * Native XMeye / Xiongmai RTSP path. The username and password are embedded in
     * the path (not HTTP-style user-info), matching the firmware's RTSP parser.
     */
    fun xmeyeLiveUrl(profile: DvrProfile, channelIndex: Int, quality: StreamQuality): String {
        val host = hostForUri(profile.host)
        val user = percentEncode(profile.username)
        val password = percentEncode(profile.password)
        val stream = if (quality.isSubStream) 1 else 0
        return "rtsp://$host:${profile.rtspPort}/user=$user&password=$password" +
            "&channel=${channelIndex + 1}&stream=$stream.sdp?real_stream"
    }

    fun genericUrl(profile: DvrProfile, channelIndex: Int, quality: StreamQuality): String {
        var template = profile.livePathTemplate.trim().ifBlank { DvrProfile.DEFAULT_GENERIC_TEMPLATE }
        if (!template.startsWith("rtsp://", ignoreCase = true) && !template.startsWith("rtsps://", ignoreCase = true)) {
            template = "rtsp://{host}:{rtspPort}/" + template.trimStart('/')
        }
        val host = hostForUri(profile.host)
        val replacements = linkedMapOf(
            "{host}" to host,
            "{rtspPort}" to profile.rtspPort.toString(),
            "{channel}" to (channelIndex + 1).toString(),
            "{stream}" to if (quality.isSubStream) "1" else "0",
            "{user}" to percentEncode(profile.username),
            "{password}" to percentEncode(profile.password),
            "{pass}" to percentEncode(profile.password),
        )
        var url = template
        replacements.forEach { (key, value) ->
            url = url.replace(key, value, ignoreCase = true)
        }
        // Convenience: if the template didn't explicitly include credentials, inject them.
        val templateHasCredentials = template.contains("{user}", true) ||
            template.contains("{password}", true) || template.contains("{pass}", true)
        if (!templateHasCredentials && profile.username.isNotEmpty()) {
            val schemeEnd = url.indexOf("://").let { if (it < 0) 0 else it + 3 }
            val rest = url.substring(schemeEnd)
            val authorityEnd = rest.indexOf('/').let { if (it < 0) rest.length else it }
            val authority = rest.substring(0, authorityEnd)
            if (!authority.contains('@')) {
                url = url.substring(0, schemeEnd) +
                    "${percentEncode(profile.username)}:${percentEncode(profile.password)}@" + rest
            }
        }
        return url
    }

    /**
     * Returns a playback URL for real DVRs, or null if the profile doesn't support
     * recorded playback.
     */
    fun playbackUrl(
        profile: DvrProfile,
        channelIndex: Int,
        start: LocalDateTime,
        end: LocalDateTime,
        playbackPath: String? = null,
        zone: ZoneId = ZoneId.systemDefault(),
    ): String? {
        val base = "rtsp://${authority(profile)}"
        return when (profile.brand) {
            DvrBrand.HIKVISION -> hikPlaybackUrl(profile, channelIndex, start, end, playbackPath, zone)
            DvrBrand.DAHUA -> "$base/cam/playback?channel=${channelIndex + 1}&subtype=0" +
                "&starttime=${DAHUA_PLAYBACK.format(start)}&endtime=${DAHUA_PLAYBACK.format(end)}"
            // XMeye / Generic DVRIP recordings are pulled by XmeyeClient as raw H.264
            // clips and played locally, not through an RTSP playback URL.
            DvrBrand.XMEYE, DvrBrand.GENERIC, DvrBrand.AUTO -> null
        }
    }

    fun hikPlaybackUrl(
        profile: DvrProfile,
        channelIndex: Int,
        start: LocalDateTime,
        end: LocalDateTime,
        playbackPath: String? = null,
        zone: ZoneId = ZoneId.systemDefault(),
    ): String {
        val base = "rtsp://${authority(profile)}"
        val rawPath = playbackPath?.trim().orEmpty()
        val path = rawPath.substringBefore('?').takeIf { it.startsWith("/") }
            ?: "/Streaming/tracks/${(channelIndex + 1) * 100 + 1}"
        val extraParams = rawPath.substringAfter('?', "")
            .split('&')
            .filter { param ->
                param.isNotBlank() &&
                    !param.startsWith("starttime=", ignoreCase = true) &&
                    !param.startsWith("endtime=", ignoreCase = true)
            }
        val params = listOf(
            "starttime=${hikCompactUtc(start, zone)}",
            "endtime=${hikCompactUtc(end, zone)}",
        ) + extraParams
        return "$base$path?${params.joinToString("&")}"
    }

    fun hikCompactUtc(local: LocalDateTime, zone: ZoneId = ZoneId.systemDefault()): String =
        local.atZone(zone).withZoneSameInstant(ZoneOffset.UTC).format(HIK_COMPACT_UTC)

    fun hikIsapiUtc(local: LocalDateTime, zone: ZoneId = ZoneId.systemDefault()): String =
        local.atZone(zone).withZoneSameInstant(ZoneOffset.UTC)
            .format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'"))

    /** Pulls the path + query part out of a playback URI returned by ISAPI. */
    fun pathAndQueryOf(uri: String?): String? {
        val value = uri?.trim().orEmpty()
        if (value.isEmpty()) return null
        if (value.startsWith("/")) return value
        val afterScheme = value.substringAfter("://", value)
        val slash = afterScheme.indexOf('/')
        return if (slash >= 0) afterScheme.substring(slash) else null
    }
}
