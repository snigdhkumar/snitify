package com.snitrix.snitify.data.lyrics

import org.w3c.dom.Element
import org.w3c.dom.Node
import timber.log.Timber
import javax.xml.parsers.DocumentBuilderFactory

object LrcParser {

    private val LRC_LINE_REGEX = Regex("""^(?:\[\d{1,2}:\d{2}(?:\.\d{1,3})?\]\s*)+""")
    private val TIME_TAG_REGEX = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?\]""")
    private val WORD_TAG_REGEX = Regex("""<(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?>([^<]+)""")
    private val SERIALIZED_WORDS_REGEX = Regex("""^<(.+)>$""")

    fun parseLrc(lrcContent: String): List<LyricsEntry> {
        val entries = mutableListOf<LyricsEntry>()
        val lines = lrcContent.lines()

        var i = 0
        while (i < lines.size) {
            val line = lines[i].trim()
            if (line.isEmpty()) {
                i++
                continue
            }

            // Check if next line contains serialized word timings: <word:startSec:endSec|...>
            val nextLine = lines.getOrNull(i + 1)?.trim() ?: ""
            val nextLineWords = if (nextLine.startsWith("<") && nextLine.endsWith(">") && nextLine.contains(":")) {
                parseSerializedWordTimings(nextLine)
            } else null

            val timeMatches = TIME_TAG_REGEX.findAll(line).toList()
            if (timeMatches.isNotEmpty()) {
                // Strip timestamps to get raw text
                val rawText = line.replace(LRC_LINE_REGEX, "").trim()

                // Check for inline rich-sync: [00:10.00]<00:10.00> Word1 <00:10.50> Word2
                val inlineWords = if (rawText.contains("<") && rawText.contains(">")) {
                    parseInlineWordTimings(rawText)
                } else null

                val cleanText = if (inlineWords != null) {
                    rawText.replace(Regex("""<\d{1,2}:\d{2}(?:\.\d{1,3})?>"""), "").trim()
                } else {
                    rawText.replace(Regex("""^\{agent:[^}]+\}"""), "")
                        .replace(Regex("""^\{bg\}"""), "")
                        .replace(Regex("""^v\d+:"""), "")
                        .trim()
                }

                val words = nextLineWords ?: inlineWords
                val isBackground = line.contains("{bg}") || line.startsWith("[bg:")

                // A single LRC line can have multiple timestamp tags: [00:12.34][00:45.67] Chorus
                for (match in timeMatches) {
                    val min = match.groupValues[1].toLongOrNull() ?: 0L
                    val sec = match.groupValues[2].toLongOrNull() ?: 0L
                    val fracStr = match.groupValues.getOrNull(3) ?: ""
                    val millis = when (fracStr.length) {
                        1 -> fracStr.toLong() * 100
                        2 -> fracStr.toLong() * 10
                        3 -> fracStr.toLong()
                        else -> 0L
                    }
                    val timeMs = min * 60_000L + sec * 1_000L + millis

                    if (cleanText.isNotEmpty()) {
                        entries.add(
                            LyricsEntry(
                                timeMs = timeMs,
                                text = cleanText,
                                words = words,
                                isBackground = isBackground
                            )
                        )
                    }
                }

                if (nextLineWords != null) {
                    i++ // Skip the consumed word timings line
                }
            }
            i++
        }

        return entries.sorted()
    }

    private fun parseSerializedWordTimings(line: String): List<WordTimestamp>? {
        return try {
            val content = line.removePrefix("<").removeSuffix(">")
            val segments = content.split("|")
            val words = mutableListOf<WordTimestamp>()
            for (seg in segments) {
                val parts = seg.split(":")
                if (parts.size >= 3) {
                    val text = parts[0]
                    val startSec = parts[1].toDoubleOrNull() ?: 0.0
                    val endSec = parts[2].toDoubleOrNull() ?: 0.0
                    words.add(
                        WordTimestamp(
                            text = text,
                            startMs = (startSec * 1000).toLong(),
                            endMs = (endSec * 1000).toLong()
                        )
                    )
                }
            }
            words.ifEmpty { null }
        } catch (e: Exception) {
            null
        }
    }

    private fun parseInlineWordTimings(content: String): List<WordTimestamp>? {
        val matches = WORD_TAG_REGEX.findAll(content).toList()
        if (matches.isEmpty()) return null

        val words = mutableListOf<WordTimestamp>()
        for (idx in matches.indices) {
            val curr = matches[idx]
            val min = curr.groupValues[1].toLongOrNull() ?: 0L
            val sec = curr.groupValues[2].toLongOrNull() ?: 0L
            val fracStr = curr.groupValues.getOrNull(3) ?: ""
            val millis = when (fracStr.length) {
                1 -> fracStr.toLong() * 100
                2 -> fracStr.toLong() * 10
                3 -> fracStr.toLong()
                else -> 0L
            }
            val startMs = min * 60_000L + sec * 1_000L + millis
            val text = curr.groupValues[4]

            // End time is either the next word's start time, or start + 500ms
            val endMs = if (idx + 1 < matches.size) {
                val next = matches[idx + 1]
                val nMin = next.groupValues[1].toLongOrNull() ?: 0L
                val nSec = next.groupValues[2].toLongOrNull() ?: 0L
                val nFracStr = next.groupValues.getOrNull(3) ?: ""
                val nMillis = when (nFracStr.length) {
                    1 -> nFracStr.toLong() * 100
                    2 -> nFracStr.toLong() * 10
                    3 -> nFracStr.toLong()
                    else -> 0L
                }
                nMin * 60_000L + nSec * 1_000L + nMillis
            } else {
                startMs + 600L
            }

            words.add(WordTimestamp(text = text, startMs = startMs, endMs = endMs))
        }

        return words.ifEmpty { null }
    }

    fun parseTTML(ttml: String): List<LyricsEntry> {
        val entries = mutableListOf<LyricsEntry>()
        try {
            val factory = DocumentBuilderFactory.newInstance()
            factory.isNamespaceAware = true
            try { factory.setFeature("http://xml.org/sax/features/external-general-entities", false) } catch (_: Exception) {}
            try { factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false) } catch (_: Exception) {}

            val builder = factory.newDocumentBuilder()
            val doc = builder.parse(ttml.byteInputStream())
            val root = doc.documentElement

            var globalOffsetMs = 0L
            val head = findChild(root, "head")
            if (head != null) {
                val meta = findChild(head, "metadata")
                if (meta != null) {
                    val audio = findChild(meta, "audio")
                    if (audio != null) {
                        val offsetSec = audio.getAttribute("lyricOffset").toDoubleOrNull() ?: 0.0
                        globalOffsetMs = (offsetSec * 1000).toLong()
                    }
                }
            }

            val body = findChild(root, "body") ?: return emptyList()
            walkTTML(body, entries, globalOffsetMs)
        } catch (e: Exception) {
            Timber.e(e, "LrcParser: Failed to parse TTML")
        }
        return entries.sorted()
    }

    private fun walkTTML(element: Element, entries: MutableList<LyricsEntry>, offsetMs: Long) {
        var child = element.firstChild
        while (child != null) {
            if (child is Element) {
                val localName = child.localName ?: child.nodeName.substringAfterLast(':')
                if (localName == "p") {
                    parseTTMLParagraph(child, entries, offsetMs)
                } else {
                    walkTTML(child, entries, offsetMs)
                }
            }
            child = child.nextSibling
        }
    }

    private fun parseTTMLParagraph(p: Element, entries: MutableList<LyricsEntry>, offsetMs: Long) {
        val beginAttr = p.getAttribute("begin").ifEmpty { findFirstSpanBegin(p) ?: "" }
        val startMs = (parseTtmlTime(beginAttr) * 1000).toLong() + offsetMs

        val words = mutableListOf<WordTimestamp>()
        val textBuilder = StringBuilder()
        var isBg = p.getAttribute("ttm:role") == "x-bg"

        var spanNode = p.firstChild
        while (spanNode != null) {
            if (spanNode is Element) {
                val spanName = spanNode.localName ?: spanNode.nodeName.substringAfterLast(':')
                if (spanName == "span") {
                    val role = spanNode.getAttribute("ttm:role").ifEmpty { spanNode.getAttribute("role") }
                    if (role == "x-bg") isBg = true

                    val spanBegin = spanNode.getAttribute("begin")
                    val spanEnd = spanNode.getAttribute("end")
                    val spanText = spanNode.textContent ?: ""

                    if (spanBegin.isNotEmpty() && spanEnd.isNotEmpty()) {
                        val wordStart = (parseTtmlTime(spanBegin) * 1000).toLong() + offsetMs
                        val wordEnd = (parseTtmlTime(spanEnd) * 1000).toLong() + offsetMs
                        val next = spanNode.nextSibling
                        val hasSpace = spanText.endsWith(" ") || (next?.nodeType == Node.TEXT_NODE && next.textContent?.firstOrNull()?.isWhitespace() == true)

                        words.add(WordTimestamp(text = spanText.trim(), startMs = wordStart, endMs = wordEnd, hasTrailingSpace = hasSpace))
                        textBuilder.append(spanText)
                        if (hasSpace && !spanText.endsWith(" ")) textBuilder.append(" ")
                    } else if (spanText.isNotBlank()) {
                        textBuilder.append(spanText).append(" ")
                    }
                }
            } else if (spanNode.nodeType == Node.TEXT_NODE) {
                val txt = spanNode.textContent ?: ""
                if (txt.isNotBlank()) textBuilder.append(txt)
            }
            spanNode = spanNode.nextSibling
        }

        val fullText = textBuilder.toString().trim()
        if (fullText.isNotEmpty()) {
            entries.add(
                LyricsEntry(
                    timeMs = startMs,
                    text = fullText,
                    words = words.ifEmpty { null },
                    isBackground = isBg
                )
            )
        }
    }

    private fun findFirstSpanBegin(p: Element): String? {
        var child = p.firstChild
        while (child != null) {
            if (child is Element && (child.localName ?: child.nodeName.substringAfterLast(':')) == "span") {
                val b = child.getAttribute("begin")
                if (b.isNotEmpty()) return b
            }
            child = child.nextSibling
        }
        return null
    }

    private fun parseTtmlTime(timeStr: String): Double {
        val t = timeStr.trim()
        if (t.isEmpty()) return 0.0

        val c1 = t.indexOf(':')
        if (c1 != -1) {
            val c2 = t.lastIndexOf(':')
            return if (c1 == c2) {
                val min = t.substring(0, c1).toIntOrNull() ?: 0
                val sec = t.substring(c1 + 1).toDoubleOrNull() ?: 0.0
                min * 60.0 + sec
            } else {
                val hr = t.substring(0, c1).toIntOrNull() ?: 0
                val min = t.substring(c1 + 1, c2).toIntOrNull() ?: 0
                val sec = t.substring(c2 + 1).toDoubleOrNull() ?: 0.0
                hr * 3600.0 + min * 60.0 + sec
            }
        }
        if (t.endsWith("ms")) return (t.substring(0, t.length - 2).toDoubleOrNull() ?: 0.0) / 1000.0
        val s = if (t.endsWith("s") || t.endsWith("m")) t.substring(0, t.length - 1) else t
        val v = s.toDoubleOrNull() ?: 0.0
        return if (t.endsWith("m")) v * 60.0 else v
    }

    private fun findChild(parent: Element, name: String): Element? {
        var child = parent.firstChild
        while (child != null) {
            if (child is Element && (child.localName ?: child.nodeName.substringAfterLast(':')) == name) {
                return child
            }
            child = child.nextSibling
        }
        return null
    }

    fun parsePlainText(plain: String): List<LyricsEntry> {
        return plain.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapIndexed { idx, line ->
                LyricsEntry(
                    timeMs = idx * 3000L, // dummy timing for scroll spacing
                    text = line
                )
            }
    }
}
