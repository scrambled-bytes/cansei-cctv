package com.scrambledbytes.canseicctv.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DahuaTextTest {

    @Test
    fun `parses key value lines with CRLF`() {
        val text = "type=DH-XVR5108HS-I3\r\nresult=true\r\nempty=\r\nnoequals\r\n"
        val values = DahuaText.parseKeyValues(text)
        assertEquals("DH-XVR5108HS-I3", values["type"])
        assertEquals("true", values["result"])
        assertEquals("", values["empty"])
    }

    @Test
    fun `parses indexed items in index order`() {
        val text = """
            found=2
            items[1].StartTime=2024-01-15 11:00:00
            items[0].StartTime=2024-01-15 10:00:00
            items[0].EndTime=2024-01-15 10:30:00
            items[1].EndTime=2024-01-15 11:15:00
            items[1].FilePath=/mnt/sd/2024-01-15/001/dav/11/11.00.00-11.15.00[M][0@0][0].dav
        """.trimIndent()
        val items = DahuaText.parseIndexedItems(text)
        assertEquals(2, items.size)
        assertEquals("2024-01-15 10:00:00", items[0]["StartTime"])
        assertEquals("2024-01-15 11:00:00", items[1]["StartTime"])
        assertTrue(items[1]["FilePath"]!!.endsWith(".dav"))
    }

    @Test
    fun `parses channel titles sorted by index with gaps`() {
        val text = """
            table.ChannelTitle[2].Name=Backyard
            table.ChannelTitle[0].Name=Front Gate
            table.ChannelTitle[4].Name=Side Porch
            table.ChannelTitle[0].NameColor=1
        """.trimIndent()
        val titles = DahuaText.parseChannelTitles(text)
        assertEquals(listOf("Front Gate", "", "Backyard", "", "Side Porch"), titles)
    }

    @Test
    fun `counts config table entries`() {
        val text = """
            table.Encode[0].MainFormat[0].Video.Width=1920
            table.Encode[1].MainFormat[0].Video.Width=1920
            table.Encode[2].ExtraFormat[0].Video.Width=704
            table.Encode[2].MainFormat[0].Video.Width=1920
        """.trimIndent()
        assertEquals(3, DahuaText.tableEntryCount(text, "Encode"))
        assertEquals(0, DahuaText.tableEntryCount(text, "Snap"))
    }
}
