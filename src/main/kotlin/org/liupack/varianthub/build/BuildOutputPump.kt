package org.liupack.varianthub.build

import org.liupack.varianthub.util.Redactor
import java.io.InputStream

/**
 * 并发读取进程的多路输出，逐行脱敏后交给 sink。
 *
 * 独立成对象以便用 ByteArrayInputStream 单测（不需要真的起进程）。
 */
object BuildOutputPump {

    fun pump(streams: List<InputStream>, redactor: Redactor, sink: (String) -> Unit) {
        val lock = Any()
        val threads = streams.mapIndexed { index, stream ->
            Thread {
                stream.bufferedReader().useLines { lines ->
                    for (line in lines) {
                        synchronized(lock) { sink(redactor.redact(line)) }
                    }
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
}
