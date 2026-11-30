package org.liupack.varianthub.model

/**
 * 一个可构建的 Android application 模块。
 *
 * @author liuxin5690@ystpay.cn
 * @since 2026/11/30
 */
data class AppTarget(
    val modulePath: String,
    val moduleName: String,
    val variants: List<ReleaseVariant>,
    val existingSigningNames: List<String>,
    /** 工程里已有的 signingConfig（仅路径与 alias），用于"从项目导入"。 */
    val projectSigningConfigs: List<ProjectSigningConfig> = emptyList(),
)
