package org.liupack.varianthub.util

import java.io.File

/**
 * 路径解析与规范化。
 *
 * @author LiuPack
 */
object PathUtil {
    /** 把可能为相对路径的配置解析到 [baseDir] 下；已是绝对路径则原样返回。 */
    fun resolve(baseDir: File?, path: String): File {
        val trimmed = path.trim()
        if (trimmed.isEmpty()) return File("")
        val file = File(trimmed)
        return if (file.isAbsolute || baseDir == null) file else File(baseDir, trimmed)
    }

    /** 统一使用正斜杠，便于写进 Groovy / properties。 */
    fun toUnixSeparators(file: File): String = file.absolutePath.replace('\\', '/')
}
