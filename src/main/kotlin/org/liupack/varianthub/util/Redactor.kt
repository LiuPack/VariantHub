/**
 * @author LiuPack
 */
package org.liupack.varianthub.util

/**
 * 日志脱敏：构建开始前登记本次口令，所有输出行、异常消息统一替换为掩码。
 */
class Redactor {

    private val secrets = LinkedHashSet<String>()

    fun register(secret: String?) {
        val value = secret?.trim()
        if (value != null && value.length >= MIN_LENGTH) secrets += value
    }

    fun registerAll(values: Iterable<String?>) = values.forEach { register(it) }

    fun isEmpty(): Boolean = secrets.isEmpty()

    fun redact(text: String): String {
        if (secrets.isEmpty() || text.isEmpty()) return text
        var result = text
        for (secret in secrets.sortedByDescending { it.length }) {
            result = result.replace(secret, MASK)
        }
        return result
    }

    private companion object {
        const val MASK = "******"
        const val MIN_LENGTH = 3
    }
}
