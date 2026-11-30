package org.liupack.varianthub.ui

import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import org.liupack.varianthub.VariantHubBundle
import org.liupack.varianthub.discovery.AndroidTargetDiscovery
import org.liupack.varianthub.discovery.DiscoveryResult
import org.liupack.varianthub.discovery.Issue
import org.liupack.varianthub.discovery.IssueSeverity
import javax.swing.Action
import javax.swing.JComponent

/**
 * 批量构建对话框。
 *
 * T1 阶段：只展示发现结果（应用 / release 变体 / 问题），用于校验与 Build Variants 面板一致；
 * 三页签（应用与变体 / 签名 / 输出与打包）在 T5 实现。
 */
class BatchBuildDialog(private val project: Project) : DialogWrapper(project) {

    private val log = Logger.getInstance(BatchBuildDialog::class.java)

    private val discovery: DiscoveryResult = runCatching {
        AndroidTargetDiscovery.forProject(project).discover()
    }.getOrElse { error ->
        DiscoveryResult(
            apps = emptyList(),
            issues = listOf(
                Issue(
                    IssueSeverity.ERROR,
                    VariantHubBundle.message(
                        "discovery.failed",
                        error.message ?: error.javaClass.simpleName,
                    ),
                ),
            ),
        )
    }

    init {
        title = VariantHubBundle.message("dialog.title")
        setSize(820, 560)
        logDiscovery()
        init()
    }

    /** 诊断日志：便于在 idea.log 中核验发现结果与 Build Variants 面板是否一致。 */
    private fun logDiscovery() {
        log.info(
            "VariantHub 发现结果：${discovery.apps.size} 个应用 / ${discovery.variantCount} 个 release 变体 / " +
                "${discovery.issues.size} 条问题",
        )
        discovery.apps.forEach { app ->
            log.info("  ${app.modulePath} (${app.moduleName}) -> ${app.variants.joinToString(",") { it.name }}")
        }
        discovery.issues.forEach { issue -> log.info("  [${issue.severity}] ${issue.message}") }
    }

    override fun createCenterPanel(): JComponent = DiscoverySummaryPanel(discovery)

    override fun createActions(): Array<Action> = arrayOf(cancelAction)
}
