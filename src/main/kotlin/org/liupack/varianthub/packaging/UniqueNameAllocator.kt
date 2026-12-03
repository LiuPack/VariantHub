/**
 * @author LiuPack
 */
package org.liupack.varianthub.packaging

/**
 * 大小写不敏感地分配唯一 zip 条目名：重名追加 `-2`、`-3`…（在扩展名之前）。
 */
class UniqueNameAllocator {

    private val used = HashSet<String>()

    fun allocate(desired: String): String {
        if (used.add(desired.lowercase())) return desired

        val extensionIndex = desired.lastIndexOf('.')
        val base = if (extensionIndex > 0) desired.substring(0, extensionIndex) else desired
        val extension = if (extensionIndex > 0) desired.substring(extensionIndex) else ""
        var index = 2
        while (true) {
            val candidate = "$base-$index$extension"
            if (used.add(candidate.lowercase())) return candidate
            index++
        }
    }

    fun reset() = used.clear()
}
