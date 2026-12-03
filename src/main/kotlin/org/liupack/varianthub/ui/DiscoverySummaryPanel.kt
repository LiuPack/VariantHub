package org.liupack.varianthub.ui

import com.intellij.ui.components.JBScrollPane
import org.liupack.varianthub.VariantHubBundle
import org.liupack.varianthub.discovery.DiscoveryResult
import org.liupack.varianthub.discovery.IssueSeverity
import java.awt.BorderLayout
import javax.swing.JPanel
import javax.swing.JTextArea

/**
 * T1 阶段的临时展示面板：把发现结果渲染成只读文本。
 * T5 会用可多选的表格（AppVariantPanel）替换它。
 *
 * @author LiuPack
 */
class DiscoverySummaryPanel(result: DiscoveryResult) : JPanel(BorderLayout()) {
    init {
        val area = JTextArea(buildText(result)).apply {
            isEditable = false
            lineWrap = true
            border = null
        }
        add(JBScrollPane(area), BorderLayout.CENTER)
    }

    companion object {
        fun buildText(result: DiscoveryResult): String = buildString {
            appendLine(VariantHubBundle.message("ui.discovery.header", result.apps.size, result.variantCount))
            if (result.apps.isEmpty()) {
                appendLine()
                appendLine(VariantHubBundle.message("ui.discovery.empty"))
            }
            for (app in result.apps) {
                appendLine()
                appendLine("${app.moduleName}  (${app.modulePath})")
                for (variant in app.variants) {
                    append("  - ").append(variant.name).append("  ").append(variant.displayName)
                    append("  version=").append(variant.versionName)
                    if (variant.signedByProject) append(VariantHubBundle.message("ui.discovery.signed"))
                    appendLine()
                    append("      ").appendLine(variant.assembleTask)
                }
            }
            if (result.issues.isNotEmpty()) {
                appendLine()
                appendLine(VariantHubBundle.message("ui.discovery.issues"))
                for (issue in result.issues) {
                    val tag = if (issue.severity == IssueSeverity.ERROR) {
                        VariantHubBundle.message("discovery.severity.error")
                    } else {
                        VariantHubBundle.message("discovery.severity.warning")
                    }
                    appendLine("[$tag] ${issue.message}")
                }
            }
        }
    }
}
