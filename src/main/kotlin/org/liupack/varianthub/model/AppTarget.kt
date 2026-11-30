package org.liupack.varianthub.model

/**
 * AppTarget
 * @author liuxin5690@ystpay.cn
 * @since 2026/11/30
 */
data class AppTarget(
    val modulePath: String,
    val moduleName: String,
    val variants: List<ReleaseVariant>,
    val existingSigningNames: List<String>,
)
