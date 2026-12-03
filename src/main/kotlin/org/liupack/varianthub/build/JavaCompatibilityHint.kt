/**
 * @author LiuPack
 */
package org.liupack.varianthub.build

/**
 * 从 Gradle 输出里识别"Gradle JDK 与工程不匹配"的典型报错，用于给出可操作提示。
 */
object JavaCompatibilityHint {

    private val MARKERS = listOf(
        "unsupported class file major version",
        "has been compiled by a more recent version",
        "unsupported java.version",
        "could not determine java version",
        "invalid source release",
        "gradle requires java",
        "java_home is set to an invalid directory",
    )

    fun isJdkMismatch(line: String): Boolean =
        MARKERS.any { marker -> line.contains(marker, ignoreCase = true) }
}
