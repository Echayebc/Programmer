package com.programmer.assistant.data

/**
 * Splits an AI markdown response into ordered explanation text blocks and code blocks,
 * extracting the programming language and an optional target file path when present.
 */
object ResponseParser {

    private val FENCE_START_REGEX = Regex("^```([^`]*)$")
    private val TITLE_ATTR_REGEX = Regex("""title\s*=\s*["']([^"']+)["']""")
    private val FILE_COMMENT_REGEX = Regex(
        """^\s*(?://|#|<!--|/\*|--)\s*(?:file|path|ملف|المسار)\s*:\s*([^\s*<>]+?)(?:\s*-->|\s*\*/)?\s*$""",
        RegexOption.IGNORE_CASE
    )
    private val PRECEDING_FILE_REGEX = Regex(
        """(?:file|path|ملف|المسار|في الملف)\s*[:：]?\s*[`'"]([^`'"\n]+?\.[a-zA-Z0-9]{1,12})[`'"]|(?:^|\s)[`']([a-zA-Z0-9_.\-/]+/[a-zA-Z0-9_.\-]+\.[a-zA-Z0-9]{1,12})[`']|\*\*([a-zA-Z0-9_.\-/]+\.[a-zA-Z0-9]{1,12})\*\*""",
        RegexOption.IGNORE_CASE
    )
    private val SIMPLE_PATH_REGEX = Regex("""^[a-zA-Z0-9_.\-/]+\.[a-zA-Z0-9]{1,12}$""")

    fun parse(markdown: String): List<ResponseBlock> {
        if (markdown.isBlank()) return emptyList()

        val lines = markdown.replace("\r\n", "\n").split("\n")
        val blocks = mutableListOf<ResponseBlock>()
        val textBuffer = StringBuilder()
        var i = 0

        fun flushText() {
            val content = textBuffer.toString().trim()
            if (content.isNotEmpty()) {
                blocks.add(ResponseBlock.TextBlock(content))
            }
            textBuffer.clear()
        }

        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trimStart()
            val match = FENCE_START_REGEX.matchEntire(trimmed.trimEnd())
            if (match != null) {
                val info = match.groupValues[1].trim()
                val (language, fencePath) = parseFenceInfo(info)
                val lastTextLine = textBuffer.toString().lines().lastOrNull { it.isNotBlank() }.orEmpty()
                val precedingPath = if (fencePath == null) extractPathFromLine(lastTextLine) else null

                flushText()

                val codeLines = mutableListOf<String>()
                i++
                while (i < lines.size && lines[i].trimStart().trimEnd() != "```") {
                    codeLines.add(lines[i])
                    i++
                }
                // Consume closing fence if present
                if (i < lines.size) i++

                val firstLinePath = if (fencePath == null && precedingPath == null) {
                    codeLines.firstOrNull()?.let { first ->
                        FILE_COMMENT_REGEX.matchEntire(first)?.groupValues?.getOrNull(1)?.trim()
                    }
                } else null

                val detectedPath = sanitizePath(fencePath ?: firstLinePath ?: precedingPath)
                blocks.add(
                    ResponseBlock.CodeBlock(
                        language = language.ifBlank { "code" },
                        code = codeLines.joinToString("\n"),
                        filePath = detectedPath
                    )
                )
            } else {
                if (textBuffer.isNotEmpty()) textBuffer.append('\n')
                textBuffer.append(line)
                i++
            }
        }

        flushText()
        return blocks
    }

    private fun parseFenceInfo(info: String): Pair<String, String?> {
        if (info.isBlank()) return "" to null

        val titleMatch = TITLE_ATTR_REGEX.find(info)
        if (titleMatch != null) {
            val lang = info.substringBefore(" ").trim()
            return lang to titleMatch.groupValues[1].trim()
        }

        // e.g. kotlin:app/src/main/Main.kt
        val colonIdx = info.indexOf(':')
        if (colonIdx > 0) {
            val lang = info.substring(0, colonIdx).trim()
            val candidate = info.substring(colonIdx + 1).trim()
            if (isLikelyFilePath(candidate)) {
                return lang to candidate
            }
        }

        // e.g. kotlin app/src/main/Main.kt
        val parts = info.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (parts.size >= 2 && isLikelyFilePath(parts[1])) {
            return parts[0] to parts[1]
        }

        // e.g. ```app/src/main/Main.kt
        if (parts.size == 1 && parts[0].contains('/') && isLikelyFilePath(parts[0])) {
            val ext = parts[0].substringAfterLast('.', "")
            return ext to parts[0]
        }

        return parts.firstOrNull().orEmpty() to null
    }

    private fun extractPathFromLine(line: String): String? {
        if (line.isBlank()) return null
        val match = PRECEDING_FILE_REGEX.find(line) ?: return null
        val raw = match.groupValues.drop(1).firstOrNull { it.isNotBlank() } ?: return null
        return raw.trim().takeIf { isLikelyFilePath(it) }
    }

    private fun isLikelyFilePath(candidate: String): Boolean {
        val cleaned = candidate.trim().removePrefix("./")
        return SIMPLE_PATH_REGEX.matches(cleaned) && !cleaned.startsWith("http")
    }

    private fun sanitizePath(path: String?): String? {
        if (path.isNullOrBlank()) return null
        val cleaned = path.trim()
            .replace('\\', '/')
            .removePrefix("./")
            .removePrefix("/")
        if (cleaned.contains("..")) return null
        return cleaned.takeIf { it.isNotBlank() }
    }
}
