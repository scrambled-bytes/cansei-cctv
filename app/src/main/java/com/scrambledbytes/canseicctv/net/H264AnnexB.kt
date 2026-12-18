package com.scrambledbytes.canseicctv.net

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream

/** One H.264 NAL unit (header byte + RBSP, without Annex-B start code). */
data class H264Nal(val type: Int, val bytes: ByteArray) {
    fun withStartCode(): ByteArray {
        val out = ByteArray(4 + bytes.size)
        out[0] = 0
        out[1] = 0
        out[2] = 0
        out[3] = 1
        System.arraycopy(bytes, 0, out, 4, bytes.size)
        return out
    }
}

/** One coded picture / access unit of H.264 Annex-B data. */
data class H264AccessUnit(val nals: List<H264Nal>, val keyframe: Boolean) {
    /**
     * Annex-B sample data suitable for MediaMuxer. Keeps only VCL slices and
     * SEI: parameter sets live in the MP4 csd-0/csd-1 boxes, while XMeye
     * firmware also prepends vendor metadata NALs (types 28/29), AUDs and
     * filler data that decoders must not see inside a sample.
     */
    fun sampleBytes(): ByteArray? {
        val out = ByteArrayOutputStream()
        for (nal in nals) {
            if (nal.type !in 1..6) continue
            out.write(nal.withStartCode())
        }
        val bytes = out.toByteArray()
        return bytes.takeIf { it.isNotEmpty() }
    }
}

data class H264SpsInfo(
    val width: Int,
    val height: Int,
    val fps: Double?,
)

/**
 * Streaming Annex-B reader + access-unit grouper + SPS parser. Pure Kotlin and
 * Android-independent so it can be unit tested on the JVM.
 */
object H264AnnexB {

    class AnnexBReader(private val input: InputStream) : AutoCloseable {
        private val buffered = BufferedInputStream(input, 64 * 1024)
        private val current = ByteArrayOutputStream(64 * 1024)
        private var zeroCount = 0
        private var sawStartCode = false
        private var eof = false

        /** Returns the next NAL unit or null at end of stream. */
        fun nextNal(): H264Nal? {
            if (eof) return null
            while (true) {
                val value = buffered.read()
                if (value < 0) {
                    eof = true
                    if (sawStartCode && current.size() > 0) {
                        val bytes = current.toByteArray()
                        current.reset()
                        return makeNal(bytes)
                    }
                    return null
                }
                val byte = value and 0xFF
                if (byte == 0) {
                    zeroCount += 1
                    continue
                }
                if (byte == 1 && zeroCount >= 2) {
                    // Start code found. Any bytes collected so far belong to the previous NAL.
                    if (sawStartCode && current.size() > 0) {
                        val bytes = current.toByteArray()
                        current.reset()
                        zeroCount = 0
                        val nal = makeNal(bytes)
                        if (nal != null) return nal
                    } else {
                        current.reset()
                        zeroCount = 0
                        sawStartCode = true
                    }
                    continue
                }
                if (sawStartCode) {
                    repeat(zeroCount) { current.write(0) }
                    current.write(byte)
                }
                zeroCount = 0
            }
        }

        private fun makeNal(bytes: ByteArray): H264Nal? {
            if (bytes.isEmpty()) return null
            val type = bytes[0].toInt() and 0x1F
            return H264Nal(type, bytes)
        }

        override fun close() {
            buffered.close()
        }
    }

    /** Iterates access units from a raw Annex-B stream. */
    fun accessUnits(input: InputStream): Sequence<H264AccessUnit> = sequence {
        val reader = AnnexBReader(input)
        try {
            var nals = ArrayList<H264Nal>()
            var hasVcl = false
            var keyframe = false

            fun take(): H264AccessUnit? {
                if (!hasVcl || nals.isEmpty()) {
                    nals = ArrayList()
                    hasVcl = false
                    keyframe = false
                    return null
                }
                val unit = H264AccessUnit(nals, keyframe)
                nals = ArrayList()
                hasVcl = false
                keyframe = false
                return unit
            }

            while (true) {
                val nal = reader.nextNal() ?: break
                when (nal.type) {
                    9 -> { // AUD starts a new access unit
                        take()?.let { yield(it) }
                    }
                    7, 8, 6 -> { // SPS / PPS / SEI precede the next picture
                        if (hasVcl) take()?.let { yield(it) }
                        nals.add(nal)
                    }
                    1, 5 -> {
                        val firstMb = sliceFirstMb(nal.bytes)
                        if (hasVcl && firstMb == 0) {
                            take()?.let { yield(it) }
                        }
                        nals.add(nal)
                        hasVcl = true
                        if (nal.type == 5) {
                            keyframe = true
                        } else {
                            val sliceType = sliceType(nal.bytes)
                            if (sliceType == 2 || sliceType == 7) keyframe = true
                        }
                    }
                    else -> {
                        if (hasVcl) take()?.let { yield(it) }
                        nals.add(nal)
                    }
                }
            }
            take()?.let { yield(it) }
        } finally {
            reader.close()
        }
    }

    fun inspectFile(file: File): H264StreamSummary {
        var sps: H264Nal? = null
        var pps: H264Nal? = null
        var frames = 0
        var framesAfterFirstKeyframe = 0
        var sawKeyframe = false
        file.inputStream().use { input ->
            for (unit in accessUnits(input)) {
                frames += 1
                for (nal in unit.nals) {
                    if (nal.type == 7 && sps == null) sps = nal
                    if (nal.type == 8 && pps == null) pps = nal
                }
                if (unit.keyframe) sawKeyframe = true
                if (sawKeyframe) framesAfterFirstKeyframe += 1
            }
        }
        val spsInfo = sps?.let { parseSps(it.bytes) }
        return H264StreamSummary(
            sps = sps,
            pps = pps,
            totalFrames = frames,
            framesAfterFirstKeyframe = framesAfterFirstKeyframe,
            spsInfo = spsInfo,
        )
    }

    data class H264StreamSummary(
        val sps: H264Nal?,
        val pps: H264Nal?,
        val totalFrames: Int,
        val framesAfterFirstKeyframe: Int,
        val spsInfo: H264SpsInfo?,
    )

    /** Parses the slice header's first two ue(v) fields. Returns -1 on error. */
    fun sliceFirstMb(nalBytes: ByteArray): Int {
        val rbsp = rbspFromNal(nalBytes, 24) ?: return 0
        val reader = BitReader(rbsp)
        return runCatching { reader.readUE() }.getOrDefault(0)
    }

    fun sliceType(nalBytes: ByteArray): Int {
        val rbsp = rbspFromNal(nalBytes, 32) ?: return -1
        val reader = BitReader(rbsp)
        return runCatching {
            reader.readUE()
            reader.readUE()
        }.getOrDefault(-1)
    }

    /** Removes emulation-prevention bytes from the NAL payload (after header byte). */
    fun rbspFromNal(nalBytes: ByteArray, maxBytes: Int = Int.MAX_VALUE): ByteArray? {
        if (nalBytes.size < 2) return null
        val initialSize = if (maxBytes >= Int.MAX_VALUE - 8) nalBytes.size else minOf(nalBytes.size, maxBytes + 8)
        val out = ByteArrayOutputStream(initialSize)
        var zeros = 0
        var i = 1
        while (i < nalBytes.size && out.size() < maxBytes) {
            val b = nalBytes[i].toInt() and 0xFF
            if (zeros >= 2 && b == 3) {
                zeros = 0
                i += 1
                continue
            }
            out.write(b)
            if (b == 0) zeros += 1 else zeros = 0
            i += 1
        }
        return out.toByteArray()
    }

    fun parseSps(nalBytes: ByteArray): H264SpsInfo? {
        val rbsp = rbspFromNal(nalBytes) ?: return null
        return runCatching {
            val bits = BitReader(rbsp)
            val profileIdc = bits.readBits(8)
            bits.readBits(8) // constraint flags + reserved
            bits.readBits(8) // level_idc
            bits.readUE() // seq_parameter_set_id
            var chromaFormatIdc = 1
            var separateColourPlane = false
            if (profileIdc in HIGH_PROFILES) {
                chromaFormatIdc = bits.readUE()
                if (chromaFormatIdc == 3) separateColourPlane = bits.readBit() == 1
                bits.readUE() // bit_depth_luma_minus8
                bits.readUE() // bit_depth_chroma_minus8
                bits.readBit() // qpprime_y_zero_transform_bypass_flag
                val seqScalingMatrixPresent = bits.readBit() == 1
                if (seqScalingMatrixPresent) {
                    val count = if (chromaFormatIdc != 3) 8 else 12
                    for (i in 0 until count) {
                        val present = bits.readBit() == 1
                        if (present) skipScalingList(bits, if (i < 6) 16 else 64)
                    }
                }
            }
            bits.readUE() // log2_max_frame_num_minus4
            val picOrderCntType = bits.readUE()
            if (picOrderCntType == 0) {
                bits.readUE() // log2_max_pic_order_cnt_lsb_minus4
            } else if (picOrderCntType == 1) {
                bits.readBit() // delta_pic_order_always_zero_flag
                bits.readSE() // offset_for_non_ref_pic
                bits.readSE() // offset_for_top_to_bottom_field
                val cycle = bits.readUE()
                repeat(cycle.coerceAtMost(256)) { bits.readSE() }
            }
            bits.readUE() // max_num_ref_frames
            bits.readBit() // gaps_in_frame_num_value_allowed_flag
            val picWidthInMbsMinus1 = bits.readUE()
            val picHeightInMapUnitsMinus1 = bits.readUE()
            val frameMbsOnlyFlag = bits.readBit() == 1
            if (!frameMbsOnlyFlag) bits.readBit() // mb_adaptive_frame_field_flag
            bits.readBit() // direct_8x8_inference_flag
            var cropLeft = 0
            var cropRight = 0
            var cropTop = 0
            var cropBottom = 0
            if (bits.readBit() == 1) {
                cropLeft = bits.readUE()
                cropRight = bits.readUE()
                cropTop = bits.readUE()
                cropBottom = bits.readUE()
            }
            var fps: Double? = null
            if (bits.readBit() == 1) {
                fps = parseVuiFps(bits)
            }
            val chromaArrayType = if (separateColourPlane) 0 else chromaFormatIdc
            val cropUnitX: Int
            val cropUnitY: Int
            if (chromaArrayType == 0) {
                cropUnitX = 1
                cropUnitY = 2 - (if (frameMbsOnlyFlag) 1 else 0)
            } else {
                val subWidthC = if (chromaFormatIdc == 1 || chromaFormatIdc == 2) 2 else 1
                val subHeightC = if (chromaFormatIdc == 1) 2 else 1
                cropUnitX = subWidthC
                cropUnitY = subHeightC * (2 - (if (frameMbsOnlyFlag) 1 else 0))
            }
            val width = (picWidthInMbsMinus1 + 1) * 16 - (cropLeft + cropRight) * cropUnitX
            val height = (2 - (if (frameMbsOnlyFlag) 1 else 0)) * (picHeightInMapUnitsMinus1 + 1) * 16 -
                (cropTop + cropBottom) * cropUnitY
            if (width <= 0 || height <= 0 || width > 16384 || height > 16384) {
                throw IllegalArgumentException("Invalid SPS dimensions")
            }
            H264SpsInfo(width = width, height = height, fps = fps?.takeIf { it in 1.0..240.0 })
        }.getOrNull()
    }

    private fun skipScalingList(bits: BitReader, size: Int) {
        var lastScale = 8
        var nextScale = 8
        repeat(size) {
            if (nextScale != 0) {
                val delta = bits.readSE()
                nextScale = (lastScale + delta + 256) % 256
            }
            if (nextScale != 0) lastScale = nextScale
        }
    }

    private fun parseVuiFps(bits: BitReader): Double? {
        // aspect_ratio_info_present_flag
        if (bits.readBit() == 1) {
            val aspect = bits.readBits(8)
            if (aspect == 255) {
                bits.readBits(16)
                bits.readBits(16)
            }
        }
        if (bits.readBit() == 1) bits.readBit() // overscan_info_present_flag + overscan_appropriate_flag
        if (bits.readBit() == 1) { // video_signal_type_present_flag
            bits.readBits(3)
            bits.readBit()
            if (bits.readBit() == 1) {
                bits.readBits(8)
                bits.readBits(8)
                bits.readBits(8)
            }
        }
        if (bits.readBit() == 1) { // chroma_loc_info_present_flag
            bits.readUE()
            bits.readUE()
        }
        return if (bits.readBit() == 1) { // timing_info_present_flag
            val numUnitsInTick = bits.readBits(32).toLong() and 0xFFFFFFFFL
            val timeScale = bits.readBits(32).toLong() and 0xFFFFFFFFL
            bits.readBit() // fixed_frame_rate_flag
            if (numUnitsInTick > 0 && timeScale > 0) {
                timeScale.toDouble() / (2.0 * numUnitsInTick.toDouble())
            } else null
        } else null
    }

    private val HIGH_PROFILES = setOf(100, 110, 122, 244, 44, 83, 86, 118, 128, 138, 139, 134, 135)

    private class BitReader(private val data: ByteArray) {
        private var bitPos = 0
        private val totalBits = data.size * 8

        fun readBit(): Int {
            if (bitPos >= totalBits) throw IndexOutOfBoundsException("End of SPS")
            val byte = data[bitPos ushr 3].toInt() and 0xFF
            val bit = (byte ushr (7 - (bitPos and 7))) and 1
            bitPos += 1
            return bit
        }

        fun readBits(count: Int): Int {
            var value = 0
            repeat(count) { value = (value shl 1) or readBit() }
            return value
        }

        fun readUE(): Int {
            var leadingZeros = 0
            while (readBit() == 0) {
                leadingZeros += 1
                if (leadingZeros > 31) throw IllegalStateException("Invalid Exp-Golomb")
            }
            if (leadingZeros == 0) return 0
            val suffix = readBits(leadingZeros)
            return ((1 shl leadingZeros) - 1) + suffix
        }

        fun readSE(): Int {
            val ue = readUE()
            return if (ue % 2 == 1) (ue + 1) / 2 else -(ue / 2)
        }
    }
}
