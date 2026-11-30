package org.liupack.varianthub.ui

import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import org.liupack.varianthub.VariantHubBundle
import java.awt.BorderLayout
import javax.swing.JComponent
import javax.swing.JLabel
import javax.swing.JPanel

/**
 * 批量构建对话框。
 *
 * 当前为 T0 阶段的占位实现：仅验证菜单入口与对话框可正常构造，
 * 三个页面（应用与变体 / 签名 / 输出与打包）在 T5 阶段实现。
 */
class BatchBuildDialog(private val project: Project) : DialogWrapper(project) {
    init {
        title = VariantHubBundle.message("dialog.title")
        init()
    }

    override fun createCenterPanel(): JComponent = JPanel(BorderLayout()).apply {
        add(JLabel(VariantHubBundle.message("dialog.placeholder")), BorderLayout.CENTER)
    }

    override fun getPreferredFocusedComponent(): JComponent? = null
}
