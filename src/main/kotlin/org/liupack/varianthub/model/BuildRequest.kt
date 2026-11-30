package org.liupack.varianthub.model

/**
 * BuildRequest
 * @author liuxin5690@ystpay.cn
 * @since 2026/11/30
 */
data class BuildRequest(
    val apps: List<AppSelection>,
    val profileByModule: Map<String, SigningChoice>,
    val outputDir: String,
    val zipNameTemplate: String,
    val entryNameTemplate: String,
    val continueOnFailure: Boolean,
    val packPartial: Boolean,
    val includeMappings: Boolean,
    val includeChecksums: Boolean,
    val compression: ZipCompression,
    val offline: Boolean,
    val extraGradleArgs: String,
)
