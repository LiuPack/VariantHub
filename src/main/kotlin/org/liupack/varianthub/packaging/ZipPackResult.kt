package org.liupack.varianthub.packaging

import java.nio.file.Path

/**
 * 打包结果。
 *
 * @author LiuPack
 */
sealed interface ZipPackResult {
    data class Packed(
        val zip: Path,
        val entryCount: Int,
        val bytes: Long,
    ) : ZipPackResult

    data class Failed(
        val failure: ZipPackFailure,
        val detail: String,
    ) : ZipPackResult
}
