package com.scrambledbytes.canseicctv.player

import android.media.MediaCodec
import android.media.MediaFormat
import android.media.MediaMuxer
import com.scrambledbytes.canseicctv.net.DvrErrorKind
import com.scrambledbytes.canseicctv.net.DvrException
import com.scrambledbytes.canseicctv.net.H264AnnexB
import java.io.File
import java.nio.ByteBuffer

/**
 * Losslessly wraps a raw H.264 Annex-B elementary stream (as sent by XMeye DVR
 * playback) into an MP4 container using Android's MediaMuxer. No video is
 * re-encoded; sample timestamps are spread evenly over the clip's known duration.
 */
object H264Mp4Remuxer {

    fun remux(rawH264: File, outputMp4: File, durationSeconds: Double) {
        val summary = H264AnnexB.inspectFile(rawH264)
        val sps = summary.sps
            ?: throw DvrException("The DVR recording has no H.264 SPS header.", DvrErrorKind.PARSE)
        val pps = summary.pps
            ?: throw DvrException("The DVR recording has no H.264 PPS header.", DvrErrorKind.PARSE)
        val frameCount = summary.framesAfterFirstKeyframe
        if (frameCount <= 0) {
            throw DvrException("The DVR recording contains no playable H.264 frames.", DvrErrorKind.PARSE)
        }

        val width = summary.spsInfo?.width?.takeIf { it > 0 } ?: 1280
        val height = summary.spsInfo?.height?.takeIf { it > 0 } ?: 720
        val frameDurationUs = when {
            durationSeconds > 0.1 -> (durationSeconds * 1_000_000.0 / frameCount).toLong()
            summary.spsInfo?.fps != null && summary.spsInfo.fps!! > 0.0 ->
                (1_000_000.0 / summary.spsInfo.fps!!).toLong()
            else -> 40_000L
        }.coerceAtLeast(1_000L)

        outputMp4.parentFile?.mkdirs()
        if (outputMp4.exists()) outputMp4.delete()

        val muxer = MediaMuxer(outputMp4.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        try {
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height)
            format.setByteBuffer("csd-0", ByteBuffer.wrap(sps.withStartCode()))
            format.setByteBuffer("csd-1", ByteBuffer.wrap(pps.withStartCode()))
            format.setInteger(MediaFormat.KEY_FRAME_RATE, (1_000_000L / frameDurationUs).toInt().coerceAtLeast(1))
            val track = muxer.addTrack(format)
            muxer.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var started = false
            var written = 0
            rawH264.inputStream().use { input ->
                for (unit in H264AnnexB.accessUnits(input)) {
                    if (!started) {
                        if (!unit.keyframe) continue
                        started = true
                    }
                    val sample = unit.sampleBytes() ?: continue
                    val flags = if (unit.keyframe) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                    bufferInfo.set(0, sample.size, written * frameDurationUs, flags)
                    muxer.writeSampleData(track, ByteBuffer.wrap(sample), bufferInfo)
                    written += 1
                }
            }
            if (written == 0) {
                throw DvrException("The DVR recording contains no playable H.264 frames.", DvrErrorKind.PARSE)
            }
            muxer.stop()
        } catch (e: DvrException) {
            throw e
        } catch (e: Exception) {
            throw DvrException(
                "Couldn't package the DVR recording for playback: ${e.message ?: e.javaClass.simpleName}",
                DvrErrorKind.PARSE,
                cause = e,
            )
        } finally {
            runCatching { muxer.release() }
        }
    }
}
