/**
 * @author LiuPack
 */
package org.liupack.varianthub.packaging

/**
 * 文件 / zip 条目名清洗：
 * 去掉 `<>:"/\\|?*` 与控制字符、末尾点与空格；Windows 保留名加前缀；限制长度。
 */
object NameSanitizer {

    private val ILLEGAL = Regex("[<>:\"/\\\\|?*\u0000-\u001F]")
    private val RESERVED = setOf(
        "CON", "PRN", "AUX", "NUL",
        "COM1", "COM2", "COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9",
        "LPT1", "LPT2", "LPT3", "LPT4", "LPT5", "LPT6", "LPT7", "LPT8", "LPT9",
    )

    fun sanitize(name: String, maxLength: Int = DEFAULT_MAX_LENGTH, fallback: String = "output"): String {
        var cleaned = ILLEGAL.replace(name, "").trim()
        cleaned = cleaned.trimEnd('.', ' ')
        if (cleaned.isEmpty()) return fallback
        val base = cleaned.substringBeforeLast('.', cleaned)
        if (base.uppercase() in RESERVED) {
            cleaned = "_" + cleaned
        }
        if (cleaned.length > maxLength) {
            val extension = if (cleaned.contains('.') && cleaned.substringAfterLast('.').length <= 5) {
                "." + cleaned.substringAfterLast('.')
            } else {
                ""
            }
            val keep = maxLength - extension.length
            cleaned = cleaned.substring(0, keep.coerceAtLeast(1)) + extension
        }
        return cleaned
    }

    /**
     * 清洗 zip 条目路径：保留 `/` 作为目录分隔，逐段清洗，丢弃空段与 `.`/`..`。
     */
    fun sanitizeEntryPath(path: String, maxLength: Int = DEFAULT_MAX_LENGTH): String {
        val segments = path.split('/')
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != "." && it != ".." }
        if (segments.isEmpty()) return sanitize(path, maxLength)
        return segments.joinToString("/") { segment -> sanitize(segment, maxLength = maxLength) }
    }

    private const val DEFAULT_MAX_LENGTH = 120
}
