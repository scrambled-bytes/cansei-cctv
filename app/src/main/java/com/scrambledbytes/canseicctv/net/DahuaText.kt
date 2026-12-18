package com.scrambledbytes.canseicctv.net

/** Parsers for the simple key=value text format returned by Dahua CGI endpoints. */
object DahuaText {

    private val indexedRegex = Regex("""^items\[(\d+)]\.(.+?)=(.*)$""")
    private val channelTitleRegex = Regex("""(?:^|\.)ChannelTitle\[(\d+)]\.Name$""")

    fun parseKeyValues(text: String): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        text.lineSequence().forEach { rawLine ->
            val line = rawLine.trim('\r', '\n', ' ', '\t')
            if (line.isEmpty()) return@forEach
            val eq = line.indexOf('=')
            if (eq <= 0) return@forEach
            result[line.substring(0, eq).trim()] = line.substring(eq + 1).trim()
        }
        return result
    }

    /** Parses `items[N].Field=Value` lines into one map per item, ordered by N. */
    fun parseIndexedItems(text: String): List<Map<String, String>> {
        val items = sortedMapOf<Int, MutableMap<String, String>>()
        text.lineSequence().forEach { rawLine ->
            val match = indexedRegex.matchEntire(rawLine.trim('\r', '\n', ' ', '\t')) ?: return@forEach
            val index = match.groupValues[1].toIntOrNull() ?: return@forEach
            val field = match.groupValues[2]
            val value = match.groupValues[3]
            items.getOrPut(index) { LinkedHashMap() }[field] = value
        }
        return items.values.map { it.toMap() }
    }

    fun parseChannelTitles(text: String): List<String> {
        val titles = sortedMapOf<Int, String>()
        parseKeyValues(text).forEach { (key, value) ->
            val match = channelTitleRegex.find(key) ?: return@forEach
            val index = match.groupValues[1].toIntOrNull() ?: return@forEach
            titles[index] = value
        }
        if (titles.isEmpty()) return emptyList()
        val max = titles.lastKey()
        return (0..max).map { titles[it].orEmpty() }
    }

    /** Returns the number of channels implied by a config table such as `Encode`. */
    fun tableEntryCount(text: String, tableName: String): Int {
        val regex = Regex("""(?:^|\.)$tableName\[(\d+)]""")
        var max = -1
        text.lineSequence().forEach { line ->
            val key = line.substringBefore('=', "")
            val match = regex.find(key) ?: return@forEach
            val index = match.groupValues[1].toIntOrNull() ?: return@forEach
            if (index > max) max = index
        }
        return max + 1
    }
}
