package org.liupack.varianthub.build

import java.nio.file.Path

/**
 * 拼装命令所需的原始输入。
 *
 * @author LiuPack
 */
data class GradleCommandRequest(
    val gradleRoot: Path,
    val tasks: List<String>,
    val initScript: Path? = null,
    val secretsFile: Path? = null,
    val continueOnFailure: Boolean = false,
    val offline: Boolean = false,
    val extraArguments: String = "",
)
