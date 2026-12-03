package org.liupack.varianthub.build

import java.nio.file.Path

/**
 * 已拼装好的一次 Gradle 调用。参数里**不带任何口令**。
 *
 * @author LiuPack
 */
data class GradleCommand(
    val workingDirectory: Path,
    val executable: Path,
    val arguments: List<String>,
    /** 额外环境变量，例如把业务工程的 Gradle JDK 指向 JDK 17。 */
    val environment: Map<String, String> = emptyMap(),
) {
    fun describe(): String = (listOf(executable.toString()) + arguments).joinToString(" ")
}
