package org.liupack.varianthub.build

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.liupack.varianthub.util.Redactor
import java.io.ByteArrayInputStream
import java.nio.charset.Charset

/**
 * @author LiuPack
 */
class BuildOutputPumpTest {

    private val gbk = Charset.forName("GBK")

    @Test
    fun mergesBothStreamsAndRedacts() {
        val lines = mutableListOf<String>()
        BuildOutputPump.pump(
            listOf(
                ByteArrayInputStream("stdout: secret-pass\nsecond\n".toByteArray()),
                ByteArrayInputStream("stderr: oops\n".toByteArray()),
            ),
            Redactor().apply { register("secret-pass") },
        ) { lines += it }

        assertEquals(3, lines.size)
        assertTrue(lines.contains("stdout: ******"))
        assertTrue(lines.contains("second"))
        assertTrue(lines.contains("stderr: oops"))
    }

    @Test
    fun preservesOrderWithinOneStream() {
        val lines = java.util.Collections.synchronizedList(mutableListOf<String>())
        BuildOutputPump.pump(
            listOf(ByteArrayInputStream("a\nb\nc\n".toByteArray())),
            Redactor(),
        ) { lines += it }
        assertEquals(listOf("a", "b", "c"), lines.toList())
    }

    @Test
    fun handlesEmptyStreams() {
        val lines = mutableListOf<String>()
        BuildOutputPump.pump(
            listOf(ByteArrayInputStream(ByteArray(0)), ByteArrayInputStream(ByteArray(0))),
            Redactor(),
        ) { lines += it }
        assertTrue(lines.isEmpty())
    }

    @Test
    fun decodesGbkChineseOutput() {
        val lines = mutableListOf<String>()
        val text = "VariantHub: 已为 :appOne 注入签名\n"
        BuildOutputPump.pump(
            listOf(ByteArrayInputStream(text.toByteArray(gbk))),
            Redactor(),
            LineDecoder(gbk),
        ) { lines += it }
        assertEquals(listOf("VariantHub: 已为 :appOne 注入签名"), lines.toList())
    }

    @Test
    fun decodesUtf8ChineseOutput() {
        val lines = mutableListOf<String>()
        BuildOutputPump.pump(
            listOf(ByteArrayInputStream("中文任务\n".toByteArray(Charsets.UTF_8))),
            Redactor(),
            LineDecoder(gbk),
        ) { lines += it }
        assertEquals(listOf("中文任务"), lines.toList())
    }

    @Test
    fun handlesCrLfLineEndings() {
        val lines = mutableListOf<String>()
        BuildOutputPump.pump(
            listOf(ByteArrayInputStream("first\r\nsecond\r\n".toByteArray())),
            Redactor(),
        ) { lines += it }
        assertEquals(listOf("first", "second"), lines.toList())
    }

    @Test
    fun emitsTrailingLineWithoutNewline() {
        val lines = mutableListOf<String>()
        BuildOutputPump.pump(
            listOf(ByteArrayInputStream("no-newline".toByteArray())),
            Redactor(),
        ) { lines += it }
        assertEquals(listOf("no-newline"), lines.toList())
    }
}
