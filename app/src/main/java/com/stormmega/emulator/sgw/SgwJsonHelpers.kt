package com.stormmega.emulator.sgw

import java.net.URLDecoder
import java.util.Locale

internal object SgwJsonHelpers {
    private val COVER_BRACKET_GROUP_REGEX = Regex("""\[([^\]]+)\]""")
    private val HTML_LINE_BREAK_REGEX = Regex("""(?i)<\s*(?:br\s*/?|/p|/div|/li)\s*>""")
    private val HTML_LIST_ITEM_REGEX = Regex("""(?i)<\s*li(?:\s[^>]*)?>""")
    private val HTML_TAG_REGEX = Regex("""<[^>]+>""")
    private val NUMERIC_ENTITY_DEC_REGEX = Regex("""&#(\d+);""")
    private val NUMERIC_ENTITY_HEX_REGEX = Regex("""&#[xX]([0-9A-Fa-f]+);""")
    private val FULL_PAREN_META_REGEX = Regex(
        """\([^()]*?\s-\s((?:MK|GM|G|T|AL|JN|SF|PR|NUS|NDD|NUD|NDJ|NK4|NA4)-[A-Za-z0-9]{2,6}(?:-[A-Za-z0-9]{2,4})?)\s-\s([0-9A-Fa-f]{4,16})\)""",
        RegexOption.IGNORE_CASE,
    )
    private val CODE_NAME_REGEX = Regex(
        """\b((?:MK|GM|G|T|AL|JN|SF|PR|NUS|NDD|NUD|NDJ|NK4|NA4)-[A-Za-z0-9]{2,6}(?:-[A-Za-z0-9]{2,4})?)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val PAREN_SERIAL_HEX_REGEX = Regex(
        """\([^()]*-\s*([0-9A-Fa-f]{6,16})\s*\)""",
        RegexOption.IGNORE_CASE,
    )

    internal fun isStormTeamAuthor(translator: String?): Boolean {
        val norm = translator?.trim()?.lowercase(Locale.ROOT)?.replace(Regex("[\\s._-]+"), " ").orEmpty()
        if (norm.isBlank()) return false
        return norm == "storm" ||
            norm == "storm team" ||
            norm.contains("storm team") ||
            norm.contains("storm games")
    }

    fun isCoverConflictingWithRegions(coverUrl: String, regions: List<String>): Boolean {
        if (coverUrl.isBlank() || regions.isEmpty()) return false
        val entryRegions = normalizeRegionSet(regions)
        if (entryRegions.isEmpty() || "WW" in entryRegions || "RU" in entryRegions) return false

        val rawTail = coverUrl.substringBefore('?').substringBefore('#').substringAfterLast('/')
        val fileName = runCatching { URLDecoder.decode(rawTail, "UTF-8") }.getOrDefault(rawTail)
        val coverRegions = LinkedHashSet<String>()
        for (match in COVER_BRACKET_GROUP_REGEX.findAll(fileName)) {
            val tokens = match.groupValues[1].split(Regex("""[,/|]+"""))
            for (tok in tokens) {
                mapExplicitBracketRegionToken(tok)?.let(coverRegions::add)
            }
        }
        if (coverRegions.isEmpty() || "WW" in coverRegions) return false
        if (("US" in coverRegions || "EU" in coverRegions) && ("RU" in entryRegions || "WW" in entryRegions)) {
            return false
        }
        return coverRegions.none { it in entryRegions }
    }

    private fun normalizeRegionSet(regions: List<String>): Set<String> {
        val out = LinkedHashSet<String>()
        for (r in regions) {
            for (part in r.split(Regex("""[,/|]+"""))) {
                mapExplicitBracketRegionToken(part)?.let(out::add)
            }
        }
        return out
    }

    private fun mapExplicitBracketRegionToken(raw: String): String? {
        return when (raw.trim().uppercase(Locale.ROOT)) {
            "US", "USA", "U" -> "US"
            "EU", "EUR", "EUROPE", "E" -> "EU"
            "JP", "JPN", "JAPAN", "J" -> "JP"
            "WW", "WORLD", "W" -> "WW"
            "AU", "AUS", "AUSTRALIA" -> "AU"
            "RU", "RUSSIA" -> "RU"
            else -> null
        }
    }

    fun stripHtmlTagsAndEntities(raw: String): String {
        if (raw.isBlank()) return ""
        var text = HTML_LINE_BREAK_REGEX.replace(raw, "\n")
        text = HTML_LIST_ITEM_REGEX.replace(text, "- ")
        text = HTML_TAG_REGEX.replace(text, "")
        text = text
            .replace("&nbsp;", " ", ignoreCase = true)
            .replace("&amp;", "&", ignoreCase = true)
            .replace("&lt;", "<", ignoreCase = true)
            .replace("&gt;", ">", ignoreCase = true)
            .replace("&quot;", "\"", ignoreCase = true)
            .replace("&apos;", "'", ignoreCase = true)
            .replace("&#39;", "'")
            .replace("&ndash;", "-", ignoreCase = true)
            .replace("&mdash;", "-", ignoreCase = true)
        text = NUMERIC_ENTITY_DEC_REGEX.replace(text) { match ->
            val code = match.groupValues[1].toIntOrNull()
            if (code != null && code in 1..0x10FFFF) {
                if (code in 0x2012..0x2015) "-" else String(Character.toChars(code))
            } else {
                match.value
            }
        }
        text = NUMERIC_ENTITY_HEX_REGEX.replace(text) { match ->
            val code = match.groupValues[1].toIntOrNull(16)
            if (code != null && code in 1..0x10FFFF) {
                if (code in 0x2012..0x2015) "-" else String(Character.toChars(code))
            } else {
                match.value
            }
        }
        return text
            .replace(Regex("""[\u2012\u2013\u2014\u2015]"""), "-")
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }

    fun extractCodeNameAndSerialId(finalTitle: String): Pair<String?, String?> {
        if (finalTitle.isBlank()) return null to null
        val fullMatch = FULL_PAREN_META_REGEX.find(finalTitle)
        if (fullMatch != null) {
            val code = fullMatch.groupValues[1].trim().uppercase()
            val hex = fullMatch.groupValues[2].trim().uppercase()
            return code to hex
        }
        val code = CODE_NAME_REGEX.find(finalTitle)?.groupValues?.getOrNull(1)?.trim()?.uppercase()
        val serial = PAREN_SERIAL_HEX_REGEX.find(finalTitle)?.groupValues?.getOrNull(1)?.trim()?.uppercase()
        return code to serial
    }

}
