package org.liupack.varianthub.build

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.liupack.varianthub.util.Redactor
import java.io.ByteArrayInputStream

class BuildOutputPumpTest {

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
}
