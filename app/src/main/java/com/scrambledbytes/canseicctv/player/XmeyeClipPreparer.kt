package com.scrambledbytes.canseicctv.player

import android.content.Context
import com.scrambledbytes.canseicctv.data.DvrProfile
import com.scrambledbytes.canseicctv.data.RecordingClip
import com.scrambledbytes.canseicctv.net.DvrErrorKind
import com.scrambledbytes.canseicctv.net.DvrException
import com.scrambledbytes.canseicctv.net.XmeyeClient
import com.scrambledbytes.canseicctv.net.XmeyeRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.security.MessageDigest
import java.time.Duration
import java.time.LocalDateTime

/**
 * Downloads a time window from an XMeye/DVRIP recording into app cache and
 * remuxes it to a local MP4 so ExoPlayer can play and seek it without keeping
 * the DVR's single playback slot open.
 *
 * Hour-long DVR segments are hundreds of megabytes, so Cansei fetches short
 * windows (the DVR honours the start/end time blocks in the claim packet) and
 * prefetches the next window while the current one plays.
 */
object XmeyeClipPreparer {

    const val WINDOW_SECONDS = 30L
    private const val CACHE_SUBDIR = "xmeye-windows"
    private const val MAX_CACHE_BYTES = 300L * 1024 * 1024
    private const val RANGE_IDLE_TIMEOUT_MS = 2500

    // The recorder's embedded SoC only supports one playback/download slot at a
    // time, so all DVRIP transfers are serialised inside the app as well.
    private val downloadMutex = Mutex()

    suspend fun prepareWindow(
        context: Context,
        profile: DvrProfile,
        clip: RecordingClip,
        windowStart: LocalDateTime,
        windowEnd: LocalDateTime,
        onProgress: (Int?) -> Unit = {},
        onStage: (String) -> Unit = {},
        isCancelled: () -> Boolean = { false },
    ): File {
        val remotePath = clip.dvrPath?.takeIf { it.isNotBlank() }
            ?: throw DvrException("This clip doesn't have a DVRIP file path.", DvrErrorKind.PARSE)
        val start = if (windowStart.isBefore(clip.start)) clip.start else windowStart
        val end = if (windowEnd.isAfter(clip.end)) clip.end else windowEnd
        if (!end.isAfter(start)) {
            throw DvrException("The requested playback window is empty.", DvrErrorKind.PARSE)
        }

        val dir = File(context.cacheDir, CACHE_SUBDIR).apply { mkdirs() }
        val key = sha1("${profile.id}|${profile.host}|${profile.dvrPort}|${clip.id}|$start|$end")
        val mp4 = File(dir, "$key.mp4")
        if (mp4.isFile && mp4.length() > 0L) return mp4

        val raw = File(dir, "$key.h264.part")
        val tmpMp4 = File(dir, "$key.mp4.part")
        val windowSeconds = Duration.between(start, end).seconds.coerceAtLeast(1L).toDouble()
        val baseRecord = XmeyeRecord(
            channelIndex = clip.channelIndex,
            sizeKb = clip.dvrSizeKb,
            remotePath = remotePath,
            startRaw = clip.dvrStartRaw ?: XmeyeClient.encodeDvrTime(clip.start),
            endRaw = clip.dvrEndRaw ?: XmeyeClient.encodeDvrTime(clip.end),
            start = clip.start,
            end = clip.end,
        )
        val rangeRecord = XmeyeClient.withRange(baseRecord, start, end)
        val clipSeconds = clip.durationSeconds.coerceAtLeast(1L)
        val estimatedBytes = if (clip.dvrSizeKb > 0L) {
            (clip.dvrSizeKb * 1024.0 * windowSeconds / clipSeconds).toLong().coerceAtLeast(1L)
        } else {
            null
        }

        downloadMutex.withLock {
            // Another caller may have finished the same window while we waited.
            if (mp4.isFile && mp4.length() > 0L) return mp4
            onStage("Downloading")
            onProgress(0)
            try {
                if (isCancelled()) throw CancellationException("XCancelled")
                try {
                    XmeyeClient.download(
                        host = profile.host,
                        port = profile.dvrPort,
                        username = profile.username,
                        password = profile.password,
                        record = rangeRecord,
                        destination = raw,
                        rangeMode = true,
                        idleTimeoutMs = RANGE_IDLE_TIMEOUT_MS,
                        progressTargetBytes = estimatedBytes,
                        onProgress = { bytes, expected ->
                            val pct = if (expected != null && expected > 0L) {
                                ((bytes * 100L) / expected).toInt().coerceIn(0, 99)
                            } else {
                                null
                            }
                            onProgress(pct)
                        },
                        isCancelled = isCancelled,
                    )
                } catch (e: DvrException) {
                    if (isCancelled()) throw CancellationException("XCancelled")
                    throw e
                }
                if (isCancelled()) throw CancellationException("XCancelled")

                onStage("Preparing")
                onProgress(100)
                H264Mp4Remuxer.remux(raw, tmpMp4, windowSeconds)
                if (mp4.exists()) mp4.delete()
                if (!tmpMp4.renameTo(mp4)) {
                    tmpMp4.copyTo(mp4, overwrite = true)
                    tmpMp4.delete()
                }
                onProgress(100)
            } finally {
                runCatching { raw.delete() }
                if (tmpMp4.exists()) runCatching { tmpMp4.delete() }
            }
        }
        pruneCache(dir, keep = mp4)
        return mp4
    }

    private fun pruneCache(dir: File, keep: File) {
        val recentCutoff = System.currentTimeMillis() - 10L * 60L * 1000L
        // Remove stale partial files left by a killed process.
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.name.endsWith(".part") && file.lastModified() < recentCutoff) {
                runCatching { file.delete() }
            }
        }
        val files = dir.listFiles()?.filter { it.isFile && it.name.endsWith(".mp4") } ?: return
        var total = files.sumOf { it.length() }
        if (total <= MAX_CACHE_BYTES) return
        files.sortedBy { it.lastModified() }.forEach { file ->
            if (total <= MAX_CACHE_BYTES) return@forEach
            if (file.absolutePath == keep.absolutePath) return@forEach
            // Never unlink a window that may still be attached to ExoPlayer.
            if (file.lastModified() > recentCutoff) return@forEach
            val len = file.length()
            if (file.delete()) total -= len
        }
    }

    private fun sha1(value: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
