package org.liupack.varianthub.packaging

import org.liupack.varianthub.build.BuildCancellation
import org.liupack.varianthub.model.ZipCompression

/**
 * 打包选项。
 *
 * @author LiuPack
 */
data class ZipPackOptions(
    val compression: ZipCompression = ZipCompression.STORED,
    val allowOverwrite: Boolean = false,
    val onProgress: (copiedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> },
    val cancellation: BuildCancellation? = null,
)
