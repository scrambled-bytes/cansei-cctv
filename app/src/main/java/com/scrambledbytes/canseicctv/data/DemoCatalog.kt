package com.scrambledbytes.canseicctv.data

import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import com.scrambledbytes.canseicctv.R
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.random.Random

enum class DemoCamera(
    val title: String,
    @DrawableRes val stillRes: Int,
    @RawRes val clipRes: Int,
) {
    FRONT_GATE("Front Gate", R.drawable.demo_cam_front_gate, R.raw.demo_front_gate),
    DRIVEWAY("Driveway", R.drawable.demo_cam_driveway, R.raw.demo_driveway),
    BACKYARD("Backyard", R.drawable.demo_cam_backyard, R.raw.demo_backyard),
    SIDE_PORCH("Side Porch", R.drawable.demo_cam_side_porch, R.raw.demo_side_porch),
}

object DemoCatalog {

    val channels: List<CameraChannel> = DemoCamera.entries.mapIndexed { index, cam ->
        CameraChannel(index = index, name = cam.title)
    }

    fun demoProfile(now: Long = System.currentTimeMillis()): DvrProfile = DvrProfile(
        id = DvrProfile.DEMO_ID,
        name = "Demo Home DVR",
        brand = DvrBrand.GENERIC,
        host = "Local demo",
        httpPort = 80,
        rtspPort = 554,
        username = "",
        password = "",
        channelCount = DemoCamera.entries.size,
        channelNames = DemoCamera.entries.map { it.title },
        model = "4-channel demo · looping footage",
        isDemo = true,
        createdAt = now,
    )

    @DrawableRes
    fun stillRes(channelIndex: Int): Int =
        DemoCamera.entries.getOrElse(channelIndex) { DemoCamera.FRONT_GATE }.stillRes

    @RawRes
    fun clipRes(channelIndex: Int): Int =
        DemoCamera.entries.getOrElse(channelIndex) { DemoCamera.FRONT_GATE }.clipRes

    /**
     * Deterministic, realistic-looking schedule of recorded blocks for a date. Each
     * block plays the bundled looping clip for that camera in demo mode.
     */
    fun recordings(date: LocalDate, channelIndex: Int): List<RecordingClip> {
        if (date.isAfter(LocalDate.now())) return emptyList()
        val random = Random(date.toEpochDay() * 7919L + channelIndex * 104729L)
        val dayStart = date.atStartOfDay()
        val blocks = mutableListOf<RecordingClip>()
        var cursorMinute = if (random.nextInt(100) < 70) 0 else random.nextInt(20, 90)
        var index = 0
        while (cursorMinute < 24 * 60 - 40) {
            val length = when (random.nextInt(5)) {
                0 -> random.nextInt(110, 190)
                1 -> random.nextInt(150, 260)
                2 -> random.nextInt(190, 330)
                3 -> random.nextInt(80, 160)
                else -> random.nextInt(220, 360)
            }.coerceAtMost(24 * 60 - cursorMinute)
            if (length < 25) break
            val start = dayStart.plusMinutes(cursorMinute.toLong())
            val end = start.plusMinutes(length.toLong())
            blocks += RecordingClip(
                id = "demo-${date.toEpochDay()}-$channelIndex-$index",
                channelIndex = channelIndex,
                start = start,
                end = end,
            )
            index += 1
            val gap = when (random.nextInt(4)) {
                0 -> random.nextInt(4, 12)
                1 -> random.nextInt(8, 22)
                2 -> random.nextInt(15, 40)
                else -> random.nextInt(25, 75)
            }
            cursorMinute += length + gap
        }
        if (blocks.isEmpty()) {
            val start = dayStart.plusHours(6)
            blocks += RecordingClip(
                id = "demo-${date.toEpochDay()}-$channelIndex-0",
                channelIndex = channelIndex,
                start = start,
                end = start.with(LocalTime.of(22, 0)),
            )
        }
        return blocks
    }
}
