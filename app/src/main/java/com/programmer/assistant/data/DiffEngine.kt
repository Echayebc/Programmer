package com.programmer.assistant.data

enum class DiffLineType {
    EQUAL,
    ADDED,
    REMOVED
}

data class DiffLine(
    val type: DiffLineType,
    val content: String,
    val oldLineNumber: Int? = null,
    val newLineNumber: Int? = null
)

data class DiffResult(
    val lines: List<DiffLine>,
    val addedCount: Int,
    val removedCount: Int,
    val hasChanges: Boolean
)

/**
 * Pure Kotlin LCS-based line diff generator for reviewing changes before committing to GitHub.
 */
object DiffEngine {

    private const val MAX_DP_CELLS = 250_000

    fun compute(oldText: String, newText: String): DiffResult {
        val oldLines = splitLines(oldText)
        val newLines = splitLines(newText)

        if (oldLines == newLines) {
            return DiffResult(
                lines = oldLines.mapIndexed { idx, line ->
                    DiffLine(DiffLineType.EQUAL, line, idx + 1, idx + 1)
                },
                addedCount = 0,
                removedCount = 0,
                hasChanges = false
            )
        }

        // Trim common prefix and suffix to keep DP matrix tiny even on large files
        var prefix = 0
        while (prefix < oldLines.size && prefix < newLines.size && oldLines[prefix] == newLines[prefix]) {
            prefix++
        }

        var oldEnd = oldLines.size - 1
        var newEnd = newLines.size - 1
        while (oldEnd >= prefix && newEnd >= prefix && oldLines[oldEnd] == newLines[newEnd]) {
            oldEnd--
            newEnd--
        }

        val midOld = if (oldEnd >= prefix) oldLines.subList(prefix, oldEnd + 1) else emptyList()
        val midNew = if (newEnd >= prefix) newLines.subList(prefix, newEnd + 1) else emptyList()

        val resultLines = mutableListOf<DiffLine>()

        // Prefix
        for (i in 0 until prefix) {
            resultLines.add(DiffLine(DiffLineType.EQUAL, oldLines[i], i + 1, i + 1))
        }

        // Middle diff
        val midCells = midOld.size.toLong() * midNew.size.toLong()
        if (midOld.isEmpty()) {
            midNew.forEachIndexed { idx, line ->
                resultLines.add(DiffLine(DiffLineType.ADDED, line, null, prefix + idx + 1))
            }
        } else if (midNew.isEmpty()) {
            midOld.forEachIndexed { idx, line ->
                resultLines.add(DiffLine(DiffLineType.REMOVED, line, prefix + idx + 1, null))
            }
        } else if (midCells <= MAX_DP_CELLS) {
            resultLines.addAll(computeLcsDiff(midOld, midNew, prefix + 1, prefix + 1))
        } else {
            // Fallback for huge files to prevent excessive memory use
            midOld.forEachIndexed { idx, line ->
                resultLines.add(DiffLine(DiffLineType.REMOVED, line, prefix + idx + 1, null))
            }
            midNew.forEachIndexed { idx, line ->
                resultLines.add(DiffLine(DiffLineType.ADDED, line, null, prefix + idx + 1))
            }
        }

        // Suffix
        val suffixCount = oldLines.size - 1 - oldEnd
        for (s in 0 until suffixCount) {
            val oi = oldEnd + 1 + s
            val ni = newEnd + 1 + s
            resultLines.add(DiffLine(DiffLineType.EQUAL, oldLines[oi], oi + 1, ni + 1))
        }

        val added = resultLines.count { it.type == DiffLineType.ADDED }
        val removed = resultLines.count { it.type == DiffLineType.REMOVED }

        return DiffResult(
            lines = resultLines,
            addedCount = added,
            removedCount = removed,
            hasChanges = added > 0 || removed > 0
        )
    }

    private fun computeLcsDiff(
        oldLines: List<String>,
        newLines: List<String>,
        oldStartNum: Int,
        newStartNum: Int
    ): List<DiffLine> {
        val m = oldLines.size
        val n = newLines.size
        val dp = Array(m + 1) { IntArray(n + 1) }

        for (i in m - 1 downTo 0) {
            for (j in n - 1 downTo 0) {
                dp[i][j] = if (oldLines[i] == newLines[j]) {
                    1 + dp[i + 1][j + 1]
                } else {
                    maxOf(dp[i + 1][j], dp[i][j + 1])
                }
            }
        }

        val out = mutableListOf<DiffLine>()
        var i = 0
        var j = 0
        while (i < m && j < n) {
            when {
                oldLines[i] == newLines[j] -> {
                    out.add(DiffLine(DiffLineType.EQUAL, oldLines[i], oldStartNum + i, newStartNum + j))
                    i++
                    j++
                }
                dp[i + 1][j] >= dp[i][j + 1] -> {
                    out.add(DiffLine(DiffLineType.REMOVED, oldLines[i], oldStartNum + i, null))
                    i++
                }
                else -> {
                    out.add(DiffLine(DiffLineType.ADDED, newLines[j], null, newStartNum + j))
                    j++
                }
            }
        }
        while (i < m) {
            out.add(DiffLine(DiffLineType.REMOVED, oldLines[i], oldStartNum + i, null))
            i++
        }
        while (j < n) {
            out.add(DiffLine(DiffLineType.ADDED, newLines[j], null, newStartNum + j))
            j++
        }
        return out
    }

    private fun splitLines(text: String): List<String> {
        if (text.isEmpty()) return emptyList()
        return text.replace("\r\n", "\n").split("\n")
    }
}
