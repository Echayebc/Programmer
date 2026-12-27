package com.programmer.assistant

import com.programmer.assistant.data.ResponseBlock
import com.programmer.assistant.data.ResponseParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ResponseParserTest {

    @Test
    fun splitsArabicExplanationAndCodeBlockWithFencePath() {
        val markdown = """
            هذا شرح بالعربية قبل الكود.
            ```kotlin:app/src/main/java/Hello.kt
            fun main() {
                println("مرحبا")
            }
            ```
            وهذا شرح بعد الكود.
        """.trimIndent()

        val blocks = ResponseParser.parse(markdown)
        assertEquals(3, blocks.size)
        assertTrue(blocks[0] is ResponseBlock.TextBlock)
        assertEquals("هذا شرح بالعربية قبل الكود.", (blocks[0] as ResponseBlock.TextBlock).text)

        val codeBlock = blocks[1] as ResponseBlock.CodeBlock
        assertEquals("kotlin", codeBlock.language)
        assertEquals("app/src/main/java/Hello.kt", codeBlock.filePath)
        assertTrue(codeBlock.code.contains("println(\"مرحبا\")"))

        assertEquals("وهذا شرح بعد الكود.", (blocks[2] as ResponseBlock.TextBlock).text)
    }

    @Test
    fun extractsFilePathFromCommentInsideCode() {
        val markdown = """
            ```python
            # file: scripts/tool.py
            print("ok")
            ```
        """.trimIndent()

        val blocks = ResponseParser.parse(markdown)
        assertEquals(1, blocks.size)
        val codeBlock = blocks[0] as ResponseBlock.CodeBlock
        assertEquals("python", codeBlock.language)
        assertEquals("scripts/tool.py", codeBlock.filePath)
    }

    @Test
    fun extractsFilePathFromPrecedingArabicLine() {
        val markdown = """
            في الملف `src/utils/math.kt`:
            ```kotlin
            fun sum(a: Int, b: Int) = a + b
            ```
        """.trimIndent()

        val blocks = ResponseParser.parse(markdown)
        val codeBlock = blocks.filterIsInstance<ResponseBlock.CodeBlock>().single()
        assertEquals("src/utils/math.kt", codeBlock.filePath)
    }

    @Test
    fun handlesPlainCodeWithoutFilePath() {
        val markdown = """
            ```bash
            echo hello
            ```
        """.trimIndent()

        val blocks = ResponseParser.parse(markdown)
        val codeBlock = blocks.single() as ResponseBlock.CodeBlock
        assertEquals("bash", codeBlock.language)
        assertNull(codeBlock.filePath)
    }
}
