package org.liupack.varianthub.model

import java.nio.file.Path


/**
 * BuildOutcome
 * @author liuxin5690@ystpay.cn
 * @since 2026/11/30
 */
data class BuildOutcome(
    val exitCode: Int,
    val cancelled: Boolean,
    val taskResults: Map<String, TaskState>,
    val apks: List<ApkArtifact>,
    val failures: List<String>,
    val logFile: Path,
)
