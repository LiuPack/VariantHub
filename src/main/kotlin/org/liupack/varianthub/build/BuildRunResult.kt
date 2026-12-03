package org.liupack.varianthub.build

import java.nio.file.Path

/**
 * Gradle 进程执行结果。
 *
 * @author LiuPack
 */
sealed interface BuildRunResult {
    data class Completed(
        val exitCode: Int,
        val cancelled: Boolean,
        val logFile: Path,
    ) : BuildRunResult

    data class FailedToStart(val message: String) : BuildRunResult
}
