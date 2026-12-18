package com.scrambledbytes.canseicctv.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File

class H264AnnexBTest {

    // SPS for 640x360 baseline stream generated with x264.
    private val spsHex = "6742c01ed900a02ff97011000003000100000300320f162e48"
    private val ppsHex = "68cb83cb20"

    private fun hex(value: String): ByteArray =
        ByteArray(value.length / 2) { value.substring(it * 2, it * 2 + 2).toInt(16).toByte() }

    private fun startCode4() = byteArrayOf(0, 0, 0, 1)

    @Test
    fun `parses sps dimensions and fps`() {
        val info = H264AnnexB.parseSps(hex(spsHex))
        assertNotNull(info)
        assertEquals(640, info!!.width)
        assertEquals(360, info.height)
    }

    @Test
    fun `parses high profile 720p sps`() {
        val info = H264AnnexB.parseSps(hex("6764001facd9405005bb0110000003001000000301e0f1831960"))
        assertNotNull(info)
        assertEquals(1280, info!!.width)
        assertEquals(720, info.height)
    }

    @Test
    fun `splits annex b with three and four byte start codes and groups access units`() {
        val stream = ByteArrayOutputStreamHelper().apply {
            write(startCode4()); write(hex(spsHex))
            write(byteArrayOf(0, 0, 1)); write(hex(ppsHex))
            // IDR access unit
            write(startCode4()); write(byteArrayOf(0x65, 0x88.toByte(), 0x84.toByte(), 0x21))
            // non-IDR P slice with first_mb_in_slice = 0
            write(startCode4()); write(byteArrayOf(0x41, 0x9a.toByte(), 0x38, 0x19, 0xe0.toByte()))
            // next picture starting with non-VCL SEI then another slice
            write(startCode4()); write(byteArrayOf(0x06, 0x05, 0x01))
            write(startCode4()); write(byteArrayOf(0x41, 0x9a.toByte(), 0x54, 0x05, 0xf8.toByte()))
        }.bytes()

        val units = H264AnnexB.accessUnits(ByteArrayInputStream(stream)).toList()
        assertEquals(3, units.size)
        assertTrue(units[0].keyframe)
        assertTrue(units[0].nals.any { it.type == 7 })
        assertTrue(units[0].nals.any { it.type == 8 })
        assertTrue(units[0].nals.any { it.type == 5 })
        assertTrue(!units[1].keyframe)
        assertTrue(units[1].nals.any { it.type == 1 })
        assertTrue(units[2].nals.any { it.type == 6 })
        assertTrue(units[2].nals.any { it.type == 1 })
    }

    @Test
    fun `sample bytes drop parameter sets and aud`() {
        val unit = H264AccessUnit(
            nals = listOf(
                H264Nal(7, hex(spsHex)),
                H264Nal(8, hex(ppsHex)),
                H264Nal(5, byteArrayOf(0x65, 0x88.toByte())),
            ),
            keyframe = true,
        )
        val sample = unit.sampleBytes()
        assertNotNull(sample)
        assertEquals(6, sample!!.size)
        assertEquals(0, sample[0].toInt())
        assertEquals(0, sample[1].toInt())
        assertEquals(0, sample[2].toInt())
        assertEquals(1, sample[3].toInt())
        assertEquals(0x65, sample[4].toInt() and 0xFF)
    }

    @Test
    fun `inspects generated raw h264 file`() {
        val temp = File.createTempFile("xmeye-test", ".h264")
        try {
            temp.writeBytes(
                ByteArrayOutputStreamHelper().apply {
                    write(startCode4()); write(hex(spsHex))
                    write(startCode4()); write(hex(ppsHex))
                    write(startCode4()); write(byteArrayOf(0x65, 0x88.toByte()))
                    write(startCode4()); write(byteArrayOf(0x41, 0x9a.toByte(), 0x38))
                    write(startCode4()); write(byteArrayOf(0x41, 0x9a.toByte(), 0x54))
                }.bytes(),
            )
            val summary = H264AnnexB.inspectFile(temp)
            assertEquals(3, summary.totalFrames)
            assertEquals(3, summary.framesAfterFirstKeyframe)
            assertEquals(640, summary.spsInfo?.width)
            assertEquals(360, summary.spsInfo?.height)
        } finally {
            temp.delete()
        }
    }

    private class ByteArrayOutputStreamHelper {
        private val out = java.io.ByteArrayOutputStream()
        fun write(bytes: ByteArray) = out.write(bytes)
        fun bytes(): ByteArray = out.toByteArray()
    }
}
