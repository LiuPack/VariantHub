package org.liupack.varianthub.action

import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import org.liupack.varianthub.VariantHubBundle
import org.liupack.varianthub.ui.BatchBuildDialog
import org.liupack.varianthub.util.VariantHubIcons

/**
 * Build / Tools 菜单入口：打开批量构建 Release APK 对话框。
 *
 * @author LiuPack
 */
class BatchBuildReleaseAction : AnAction(
    VariantHubBundle.message("action.batchBuildRelease.text"),
    VariantHubBundle.message("action.batchBuildRelease.description"),
    VariantHubIcons.BatchBuild,
) {
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        e.presentation.isEnabled = e.project != null
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        BatchBuildDialog(project).show()
    }
}
