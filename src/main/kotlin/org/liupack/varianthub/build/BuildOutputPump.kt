package org.liupack.varianthub.build

import org.liupack.varianthub.util.Redactor
import java.io.ByteArrayOutputStream
import java.io.InputStream

/**
 * 并发读取进程的多路输出，按行解码（UTF-8 优先、失败回退本地编码）并脱敏后交给 sink。
 *
 * 独立成对象以便用 ByteArrayInputStream 单测（不需要真的起进程）。
 *
 * @author LiuPack
 */
object BuildOutputPump {

    fun pump(
        streams: List<InputStream>,
        redactor: Redactor,
        decoder: LineDecoder = LineDecoder(),
        sink: (String) -> Unit,
    ) {
        val lock = Any()
        val threads = streams.mapIndexed { index, stream ->
            Thread {
                readLines(stream, decoder) { line ->
                    synchronized(lock) { sink(redactor.redact(line)) }
                }
            }.apply {
                isDaemon = true
                name = "VariantHub-output-$index"
                start()
            }
        }
        for (thread in threads) {
            try {
                thread.join()
            } catch (interrupted: InterruptedException) {
                Thread.currentThread().interrupt()
                return
            }
        }
    }

    private fun readLines(stream: InputStream, decoder: LineDecoder, sink: (String) -> Unit) {
        val buffer = ByteArrayOutputStream()
        val chunk = ByteArray(8 * 1024)
        try {
            while (true) {
                val read = stream.read(chunk)
                if (read < 0) break
                var offset = 0
                for (index in 0 until read) {
                    if (chunk[index] == '\n'.code.toByte()) {
                        buffer.write(chunk, offset, index - offset)
                        sink(decodeLine(buffer, decoder))
                        buffer.reset()
                        offset = index + 1
                    }
                }
                buffer.write(chunk, offset, read - offset)
            }
            if (buffer.size() > 0) sink(decodeLine(buffer, decoder))
        } finally {
            runCatching { stream.close() }
        }
    }

    private fun decodeLine(buffer: ByteArrayOutputStream, decoder: LineDecoder): String {
        val bytes = buffer.toByteArray()
        val length = if (bytes.isNotEmpty() && bytes.last() == '\r'.code.toByte()) bytes.size - 1 else bytes.size
        return decoder.decode(bytes, length)
    }
}
