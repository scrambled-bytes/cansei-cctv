package com.scrambledbytes.canseicctv.net

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader

data class HikDeviceInfo(
    val deviceName: String = "",
    val model: String = "",
    val deviceType: String = "",
    val firmwareVersion: String = "",
)

data class HikStreamingChannel(
    val id: Int,
    val name: String,
    val enabled: Boolean,
)

data class HikSearchItem(
    val trackId: String,
    val startTime: String,
    val endTime: String,
    val playbackUri: String,
    val contentType: String,
    val codecType: String,
)

data class HikSearchPage(
    val status: String,
    val items: List<HikSearchItem>,
)

/** XML parsers for Hikvision ISAPI responses. */
object DvrXml {

    private fun newParser(xml: String): XmlPullParser {
        val factory = XmlPullParserFactory.newInstance()
        factory.isNamespaceAware = false
        val parser = factory.newPullParser()
        runCatching { parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false) }
        parser.setInput(StringReader(xml.trimStart('\uFEFF', ' ', '\n', '\r', '\t')))
        return parser
    }

    private fun XmlPullParser.localName(): String = name.orEmpty().substringAfter(':')

    fun parseHikDeviceInfo(xml: String): HikDeviceInfo {
        val parser = newParser(xml)
        var deviceName = ""
        var model = ""
        var deviceType = ""
        var firmware = ""
        var sawDeviceInfo = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (parser.localName()) {
                    "DeviceInfo" -> sawDeviceInfo = true
                    "deviceName" -> if (deviceName.isEmpty()) deviceName = parser.nextText().trim()
                    "model" -> if (model.isEmpty()) model = parser.nextText().trim()
                    "deviceType" -> if (deviceType.isEmpty()) deviceType = parser.nextText().trim()
                    "firmwareVersion" -> if (firmware.isEmpty()) firmware = parser.nextText().trim()
                }
            }
            event = parser.next()
        }
        if (!sawDeviceInfo && deviceName.isEmpty() && model.isEmpty() && deviceType.isEmpty()) {
            throw IllegalArgumentException("Not a Hikvision DeviceInfo document")
        }
        return HikDeviceInfo(deviceName, model, deviceType, firmware)
    }

    fun parseHikStreamingChannels(xml: String): List<HikStreamingChannel> {
        val parser = newParser(xml)
        val channels = mutableListOf<HikStreamingChannel>()
        var inChannel = false
        var id: Int? = null
        var name = ""
        var enabled = true
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (parser.localName()) {
                    "StreamingChannel" -> {
                        inChannel = true
                        id = null
                        name = ""
                        enabled = true
                    }
                    "id" -> if (inChannel && id == null) {
                        id = parser.nextText().trim().toIntOrNull()
                    }
                    "channelName" -> if (inChannel) {
                        name = parser.nextText().trim()
                    }
                    "enabled" -> if (inChannel) {
                        enabled = parser.nextText().trim().equals("true", ignoreCase = true)
                    }
                }
            } else if (event == XmlPullParser.END_TAG && parser.localName() == "StreamingChannel" && inChannel) {
                id?.let { channels += HikStreamingChannel(it, name, enabled) }
                inChannel = false
            }
            event = parser.next()
        }
        return channels
    }

    fun parseHikSearch(xml: String): HikSearchPage {
        val parser = newParser(xml)
        var status = ""
        val items = mutableListOf<HikSearchItem>()
        var inItem = false
        var inTimeSpan = false
        var trackId = ""
        var startTime = ""
        var endTime = ""
        var playbackUri = ""
        var contentType = ""
        var codecType = ""
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (parser.localName()) {
                    "responseStatusStrg" -> status = parser.nextText().trim()
                    "searchMatchItem" -> {
                        inItem = true
                        inTimeSpan = false
                        trackId = ""
                        startTime = ""
                        endTime = ""
                        playbackUri = ""
                        contentType = ""
                        codecType = ""
                    }
                    "trackID" -> if (inItem) trackId = parser.nextText().trim()
                    "timeSpan" -> if (inItem) inTimeSpan = true
                    "startTime" -> if (inItem && inTimeSpan) startTime = parser.nextText().trim()
                    "endTime" -> if (inItem && inTimeSpan) endTime = parser.nextText().trim()
                    "playbackURI" -> if (inItem) playbackUri = parser.nextText().trim()
                    "contentType" -> if (inItem) contentType = parser.nextText().trim()
                    "codecType" -> if (inItem) codecType = parser.nextText().trim()
                }
            } else if (event == XmlPullParser.END_TAG) {
                when (parser.localName()) {
                    "timeSpan" -> inTimeSpan = false
                    "searchMatchItem" -> if (inItem) {
                        items += HikSearchItem(trackId, startTime, endTime, playbackUri, contentType, codecType)
                        inItem = false
                    }
                }
            }
            event = parser.next()
        }
        return HikSearchPage(status, items)
    }
}
