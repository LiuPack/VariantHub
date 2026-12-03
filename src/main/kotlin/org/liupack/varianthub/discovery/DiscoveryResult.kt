package org.liupack.varianthub.discovery

import org.liupack.varianthub.model.AppTarget

/**
 * 发现结果：可构建的 app 列表 + 问题列表。
 *
 * [apps] 为空且 [issues] 含 ERROR 时，表示模型未就绪或项目中没有可构建的 app。
 *
 * @author LiuPack
 */
data class DiscoveryResult(
    val apps: List<AppTarget>,
    val issues: List<Issue>,
) {
    val hasError: Boolean get() = issues.any { it.severity == IssueSeverity.ERROR }

    val variantCount: Int get() = apps.sumOf { it.variants.size }

    val hasModel: Boolean get() = apps.isNotEmpty()
}
