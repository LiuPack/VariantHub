package org.liupack.varianthub.signing

import java.nio.file.Files
import java.nio.file.Path

/**
 * 临时 secrets 文件句柄：`close()` 删除文件与目录，并注销 shutdown hook。
 *
 * @author LiuPack
 */
class SecretsFile internal constructor(
    private val directory: Path,
    val path: Path,
) : AutoCloseable {

    private val shutdownHook = Thread({ deleteQuietly() }, "VariantHub-secrets-cleanup")

    @Volatile
    private var closed = false

    internal fun registerShutdownHook() {
        runCatching { Runtime.getRuntime().addShutdownHook(shutdownHook) }
    }

    override fun close() {
        if (closed) return
        closed = true
        runCatching { Runtime.getRuntime().removeShutdownHook(shutdownHook) }
        deleteQuietly()
    }

    private fun deleteQuietly() {
        runCatching { Files.deleteIfExists(path) }
        runCatching { Files.deleteIfExists(directory) }
    }
}
