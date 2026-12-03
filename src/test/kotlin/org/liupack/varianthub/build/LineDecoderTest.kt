package org.liupack.varianthub.build

import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.charset.Charset

/**
 * @author LiuPack
 */
class LineDecoderTest {

    private val gbk = Charset.forName("GBK")
    private val decoder = LineDecoder(gbk)

    @Test
    fun decodesUtf8Bytes() {
        val bytes = "中文任务".toByteArray(Charsets.UTF_8)
        assertEquals("中文任务", decoder.decode(bytes, bytes.size))
    }

    @Test
    fun fallsBackToGbkForLegacyOutput() {
        val bytes = "中文日志".toByteArray(gbk)
        assertEquals("中文日志", decoder.decode(bytes, bytes.size))
    }

    @Test
    fun decodesAscii() {
        val bytes = "> Task :appOne:assemble".toByteArray(Charsets.US_ASCII)
        assertEquals("> Task :appOne:assemble", decoder.decode(bytes, bytes.size))
    }

    @Test
    fun handlesEmptyInput() {
        assertEquals("", decoder.decode(ByteArray(0), 0))
    }

    @Test
    fun defaultFallbackUsesNativeEncoding() {
        val default = LineDecoder.defaultFallback()
        val native = System.getProperty("native.encoding")
        if (native != null) {
            assertEquals(Charset.forName(native), default)
        }
    }
}
