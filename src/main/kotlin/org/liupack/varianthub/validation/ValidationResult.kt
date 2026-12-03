package org.liupack.varianthub.validation

import org.liupack.varianthub.discovery.Issue

/**
 * 校验结果：问题列表 + 渲染后的名称（供预览与后续构建使用）。
 *
 * @author LiuPack
 */
data class ValidationResult(
    val issues: List<Issue>,
    val zipName: String?,
    val entryNames: List<String>,
) {
    val hasError: Boolean get() = issues.any { it.severity == org.liupack.varianthub.discovery.IssueSeverity.ERROR }

    val errorCount: Int get() = issues.count { it.severity == org.liupack.varianthub.discovery.IssueSeverity.ERROR }

    val warningCount: Int get() = issues.count { it.severity == org.liupack.varianthub.discovery.IssueSeverity.WARNING }
}
