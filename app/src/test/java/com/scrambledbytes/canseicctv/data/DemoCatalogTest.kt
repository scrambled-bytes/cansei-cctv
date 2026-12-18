package com.scrambledbytes.canseicctv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DemoCatalogTest {

    @Test
    fun `demo schedule is deterministic and sorted`() {
        val date = LocalDate.now().minusDays(1)
        val first = DemoCatalog.recordings(date, 0)
        val second = DemoCatalog.recordings(date, 0)
        assertEquals(first, second)
        assertTrue(first.isNotEmpty())
        assertEquals(first.sortedBy { it.start }, first)
    }

    @Test
    fun `demo clips stay inside the day and do not overlap`() {
        val date = LocalDate.now()
        val dayStart = date.atStartOfDay()
        val dayEnd = dayStart.plusDays(1)
        val clips = DemoCatalog.recordings(date, 2)
        assertTrue(clips.isNotEmpty())
        var previousEnd = dayStart
        clips.forEach { clip ->
            assertFalse(clip.start.isBefore(previousEnd))
            assertTrue(clip.end.isAfter(clip.start))
            assertFalse(clip.end.isAfter(dayEnd))
            assertEquals(2, clip.channelIndex)
            previousEnd = clip.end
        }
    }

    @Test
    fun `different cameras get different schedules`() {
        val date = LocalDate.now().minusDays(2)
        assertTrue(DemoCatalog.recordings(date, 0) != DemoCatalog.recordings(date, 1))
    }

    @Test
    fun `future dates have no demo recordings`() {
        assertTrue(DemoCatalog.recordings(LocalDate.now().plusDays(1), 0).isEmpty())
    }

    @Test
    fun `demo profile exposes four named channels`() {
        val profile = DemoCatalog.demoProfile()
        assertTrue(profile.isDemo)
        assertTrue(profile.supportsRecordingSearch)
        assertEquals(4, profile.channelIndices.size)
        assertEquals("Front Gate", profile.channelName(0))
        assertEquals("Side Porch", profile.channelName(3))
    }
}
