package org.liupack.varianthub.signing

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermission
import java.util.Properties

/**
 * 把口令写进系统临时目录下的独立文件，供 init 脚本读取。
 *
 * 注意：本类不记录日志、不打印内容；文件名固定为 secrets.properties。
 *
 * @author LiuPack
 */
object SecretsFileWriter {

    const val FILE_NAME = "secrets.properties"

    fun write(entries: Map<String, String>): SecretsFile {
        val directory = Files.createTempDirectory("varianthub")
        val file = directory.resolve(FILE_NAME)
        val properties = Properties().apply {
            entries.forEach { (key, value) -> setProperty(key, value) }
        }
        Files.newOutputStream(file).use { stream ->
            properties.store(stream, "VariantHub temporary secrets; deleted after build")
        }
        restrictPermissions(file)
        return SecretsFile(directory, file).also { it.registerShutdownHook() }
    }

    /** 尽力设为 600；Windows 上 POSIX 权限不可用，忽略。 */
    private fun restrictPermissions(file: Path) {
        runCatching {
            Files.setPosixFilePermissions(
                file,
                setOf(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE),
            )
        }
    }
}
