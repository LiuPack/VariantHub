package org.liupack.varianthub.packaging

import java.nio.file.Path

/**
 * 一个待写入 zip 的条目。
 *
 * @author LiuPack
 */
data class ZipEntrySource(
    val entryName: String,
    val file: Path,
)
