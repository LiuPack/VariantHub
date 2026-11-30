package org.liupack.varianthub.validation

import org.liupack.varianthub.model.ReleaseVariant
import java.nio.file.Path
import java.time.ZonedDateTime

/**
 * 校验输入：已选变体 + 输出设置快照。
 */
data class ValidationRequest(
    val projectName: String,
    val selected: List<ReleaseVariant>,
    val outputDir: Path,
    val zipTemplate: String,
    val entryTemplate: String,
    val now: ZonedDateTime,
)
