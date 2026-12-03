package org.liupack.varianthub.build

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/**
 * 解码子进程输出的一行字节。
 *
 * Windows 上 Gradle/Javac 常按系统本地编码（如 GBK）输出，而我们的 JVM 默认是 UTF-8，
 * 直接按 UTF-8 读会得到乱码。这里先严格按 UTF-8 解码，失败再回退到 [fallback]。
 *
 * @author LiuPack
 */
class LineDecoder(private val fallback: Charset = defaultFallback()) {

    fun decode(bytes: ByteArray, length: Int): String {
        if (length <= 0) return ""
        val decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return try {
            decoder.decode(ByteBuffer.wrap(bytes, 0, length)).toString()
        } catch (malformed: CharacterCodingException) {
            String(bytes, 0, length, fallback)
        }
    }

    companion object {
        /** `native.encoding` 由 JDK 17+ 提供；中文 Windows 上通常是 GBK。 */
        fun defaultFallback(): Charset =
            runCatching { Charset.forName(System.getProperty("native.encoding") ?: "UTF-8") }
                .getOrDefault(Charsets.UTF_8)
    }
}
