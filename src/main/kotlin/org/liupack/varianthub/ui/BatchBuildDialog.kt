package org.liupack.varianthub.ui

import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import org.liupack.varianthub.VariantHubBundle
import org.liupack.varianthub.discovery.AndroidTargetDiscovery
import org.liupack.varianthub.discovery.DiscoveryResult
import org.liupack.varianthub.discovery.Issue
import org.liupack.varianthub.discovery.IssueSeverity
import java.awt.BorderLayout
import java.awt.Dimension
import javax.swing.JComponent
import javax.swing.JPanel
import javax.swing.JTabbedPane

/**
 * 批量构建对话框：应用与变体 / 签名 / 输出与打包 三页签 + 底部校验栏。
 */
class BatchBuildDialog(private val project: Project) : DialogWrapper(project) {

    private val log = Logger.getInstance(BatchBuildDialog::class.java)

    private val discovery: DiscoveryResult = runCatching {
        AndroidTargetDiscovery.forProject(project).discover()
    }.getOrElse { error ->
        log.error("VariantHub：读取 Android 模型失败", error)
        DiscoveryResult(
            apps = emptyList(),
            issues = listOf(
                Issue(
                    IssueSeverity.ERROR,
                    VariantHubBundle.message("discovery.failed", error.toString()),
                ),
            ),
        )
    }

    private var appVariantPanel: AppVariantPanel? = null

    init {
        title = VariantHubBundle.message("dialog.title")
        setSize(960, 680)
        logDiscovery()
        init()
        updateState()
    }

    override fun createCenterPanel(): JComponent {
        val tabs = JTabbedPane()
        // 面板构造期间 okAction 可能尚未就绪，延后到下一轮 EDT 事件再刷新按钮状态
        val appPanel = AppVariantPanel(discovery) { _, _ ->
            javax.swing.SwingUtilities.invokeLater { updateState() }
        }
        appVariantPanel = appPanel
        tabs.addTab(VariantHubBundle.message("ui.tab.appVariants"), appPanel)
        tabs.addTab(VariantHubBundle.message("ui.tab.signing"), placeholder())
        tabs.addTab(VariantHubBundle.message("ui.tab.output"), placeholder())
        return JPanel(BorderLayout()).apply {
            preferredSize = Dimension(940, 620)
            add(tabs, BorderLayout.CENTER)
            add(createStatusBar(), BorderLayout.SOUTH)
        }
    }

    override fun createActions() =
        arrayOf(okAction.apply { putValue(javax.swing.Action.NAME, VariantHubBundle.message("ui.startBuild")) }, cancelAction)

    private fun createStatusBar(): JPanel = JPanel(BorderLayout()).apply {
        border = javax.swing.BorderFactory.createEmptyBorder(4, 8, 0, 8)
        add(
            com.intellij.ui.components.JBLabel(VariantHubBundle.message("ui.status.hint")),
            BorderLayout.WEST,
        )
    }

    private fun placeholder(): JComponent = JPanel(BorderLayout()).apply {
        border = javax.swing.BorderFactory.createEmptyBorder(16, 16, 16, 16)
        add(com.intellij.ui.components.JBLabel(VariantHubBundle.message("ui.panel.todo")), BorderLayout.NORTH)
    }

    private fun updateState() {
        val selected = appVariantPanel?.selectedCount() ?: 0
        isOKActionEnabled = selected > 0
    }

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
}
