package org.liupack.varianthub.util

import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

/**
 * 流式计算文件 SHA-256，避免整读大 APK。
 *
 * @author LiuPack
 */
object Sha256 {

    fun of(file: Path): String {
        val digest = MessageDigest.getInstance("SHA-256")
        Files.newInputStream(file).use { stream ->
            val buffer = ByteArray(BUFFER_SIZE)
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { byte -> "%02x".format(byte) }
    }

    private const val BUFFER_SIZE = 64 * 1024
}
