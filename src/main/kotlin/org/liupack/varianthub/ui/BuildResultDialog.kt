package org.liupack.varianthub.ui

import com.intellij.ide.actions.ShowFilePathAction
import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.table.JBTable
import org.liupack.varianthub.VariantHubBundle
import org.liupack.varianthub.model.ApkArtifact
import org.liupack.varianthub.model.BuildOutcome
import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.FlowLayout
import java.awt.datatransfer.StringSelection
import java.nio.file.Path
import javax.swing.JButton
import javax.swing.JComponent
import javax.swing.JPanel
import javax.swing.table.AbstractTableModel

/**
 * 构建结果弹窗：APK 列表、失败项、zip 与日志路径。
 *
 * @author LiuPack
 */
class BuildResultDialog(
    private val project: Project,
    private val outcome: BuildOutcome,
    private val zipPath: Path?,
    private val onRerunFailed: ((Set<String>) -> Unit)? = null,
) : DialogWrapper(project) {

    private val failedTasks: Set<String> =
        outcome.taskResults.filterValues { it == org.liupack.varianthub.model.TaskState.FAILED }.keys

    private val artifactModel = ArtifactTableModel(outcome.apks)
    private val table = JBTable(artifactModel)
    private val copyShaButton = JButton(VariantHubBundle.message("result.copySha256")).apply { isEnabled = false }

    init {
        title = VariantHubBundle.message("result.title")
        setSize(900, 520)
        init()
    }

    override fun createCenterPanel(): JComponent = JPanel(BorderLayout()).apply {
        preferredSize = Dimension(880, 460)
        add(JBLabel(summaryText()), BorderLayout.NORTH)
        add(JBScrollPane(table), BorderLayout.CENTER)
        if (outcome.failures.isNotEmpty()) {
            val failuresArea = javax.swing.JTextArea(outcome.failures.joinToString("\n")).apply {
                isEditable = false
                lineWrap = true
                border = null
            }
            add(
                JBScrollPane(failuresArea).apply {
                    preferredSize = Dimension(880, 90)
                    border = javax.swing.BorderFactory.createTitledBorder(
                        VariantHubBundle.message("result.failuresTitle", outcome.failures.size),
                    )
                },
                BorderLayout.SOUTH,
            )
        }
    }

    override fun createSouthPanel(): JComponent? = JPanel(FlowLayout(FlowLayout.RIGHT, 6, 4)).apply {
        if (onRerunFailed != null && failedTasks.isNotEmpty()) {
            add(JButton(VariantHubBundle.message("result.rerunFailed", failedTasks.size)).apply {
                addActionListener {
                    close(OK_EXIT_CODE)
                    onRerunFailed.invoke(failedTasks)
                }
            })
        }
        add(copyShaButton.apply {
            addActionListener { copySelectedSha() }
        })
        table.selectionModel.addListSelectionListener {
            copyShaButton.isEnabled = table.selectedRow >= 0
        }
        zipPath?.let { zip ->
            add(JButton(VariantHubBundle.message("result.openZipDir")).apply {
                addActionListener { ShowFilePathAction.openFile(zip.toFile()) }
            })
            add(JButton(VariantHubBundle.message("result.copyZipPath")).apply {
                addActionListener { CopyPasteManager.getInstance().setContents(StringSelection(zip.toString())) }
            })
        }
        add(JButton(VariantHubBundle.message("result.openLog")).apply {
            addActionListener { ShowFilePathAction.openFile(outcome.logFile.toFile()) }
        })
    }

    override fun createActions(): Array<javax.swing.Action> =
        arrayOf(cancelAction.apply { putValue(javax.swing.Action.NAME, VariantHubBundle.message("result.close")) })

    private fun copySelectedSha() {
        val row = table.selectedRow
        if (row < 0) return
        val artifact = artifactModel.artifactAt(table.convertRowIndexToModel(row))
        CopyPasteManager.getInstance().setContents(StringSelection(artifact.sha256))
    }

    private fun summaryText(): String {
        val status = if (outcome.cancelled) {
            VariantHubBundle.message("result.cancelled")
        } else {
            outcome.exitCode.toString()
        }
        val zipName = zipPath?.fileName?.toString() ?: VariantHubBundle.message("result.noZip")
        return if (outcome.failures.isEmpty()) {
            VariantHubBundle.message("result.summary", outcome.apks.size, status, zipName)
        } else {
            VariantHubBundle.message(
                "result.summaryWithFailures",
                outcome.apks.size,
                outcome.failures.size,
                status,
                zipName,
            )
        }
    }

    private class ArtifactTableModel(private val artifacts: List<ApkArtifact>) : AbstractTableModel() {
        fun artifactAt(index: Int): ApkArtifact = artifacts[index]

        override fun getRowCount(): Int = artifacts.size

        override fun getColumnCount(): Int = COLUMNS.size

        override fun getColumnName(column: Int): String = COLUMNS[column]

        override fun getValueAt(rowIndex: Int, columnIndex: Int): Any {
            val artifact = artifacts[rowIndex]
            return when (columnIndex) {
                0 -> artifact.app
                1 -> artifact.variant
                2 -> artifact.file.fileName.toString()
                3 -> formatSize(artifact.bytes)
                4 -> artifact.sha256.take(16) + "…"
                5 -> if (artifact.signed) {
                    VariantHubBundle.message("result.signed")
                } else {
                    VariantHubBundle.message("result.unsigned")
                }
                else -> ""
            }
        }

        private fun formatSize(bytes: Long): String = when {
            bytes >= 1024 * 1024 -> String.format("%.1f MB", bytes / 1024.0 / 1024.0)
            bytes >= 1024 -> String.format("%.1f KB", bytes / 1024.0)
            else -> "$bytes B"
        }

        private companion object {
            val COLUMNS: List<String> = listOf(
                VariantHubBundle.message("table.variant.app"),
                VariantHubBundle.message("table.variant.variant"),
                VariantHubBundle.message("table.result.file"),
                VariantHubBundle.message("table.result.size"),
                VariantHubBundle.message("table.result.sha256"),
                VariantHubBundle.message("table.result.signature"),
            )
        }
    }
}
