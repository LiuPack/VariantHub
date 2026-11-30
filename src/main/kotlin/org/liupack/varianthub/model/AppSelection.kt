package org.liupack.varianthub.model

/**
 * 单个 app 的选择：模块路径 + 选中的 release variant 名。
 *
 * @author liuxin5690@ystpay.cn
 * @since 2026/11/30
 */
data class AppSelection(
    val modulePath: String,
    val variantNames: List<String>,
)
