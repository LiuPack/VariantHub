package org.liupack.varianthub.ui

import com.intellij.ui.BooleanTableCellRenderer
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextField
import com.intellij.ui.table.JBTable
import org.liupack.varianthub.VariantHubBundle
import org.liupack.varianthub.discovery.DiscoveryResult
import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.FlowLayout
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.JButton
import javax.swing.JPanel
import javax.swing.event.DocumentEvent
import javax.swing.event.DocumentListener

/**
 * 应用与变体页：一行一个 release 变体，跨 app 勾选。
 *
 * @author LiuPack
 */
class AppVariantPanel(
    discovery: DiscoveryResult,
    private val refreshDiscovery: () -> DiscoveryResult,
    private val onSelectionChanged: (selected: Int, total: Int) -> Unit,
) : JPanel(BorderLayout()) {

    private var tableModel = AppVariantTableModel(discovery.apps)
    private var tableConfigured = false
    private var apps = discovery.apps
    private val appCombo = javax.swing.JComboBox<String>()
    private val table = JBTable(tableModel)
    private val countLabel = JBLabel()
    private val searchField = JBTextField()

    init {
        add(createToolbar(), BorderLayout.NORTH)
        if (discovery.apps.isEmpty()) {
            add(createEmptyState(discovery), BorderLayout.CENTER)
        } else {
            configureTable()
            add(JBScrollPane(table), BorderLayout.CENTER)
            add(countLabel.apply { border = javax.swing.BorderFactory.createEmptyBorder(4, 8, 4, 8) }, BorderLayout.SOUTH)
        }
        refreshCount()
    }

    fun selectedRows(): List<VariantRow> = tableModel.selectedRows()

    fun selectedVariants(): List<org.liupack.varianthub.model.ReleaseVariant> =
        tableModel.selectedRows().map { it.variant }

    fun selectedCount(): Int = tableModel.selectedCount()

    /** 恢复上次选择。 */
    fun applySelection(tasks: Set<String>) {
        tableModel.applySelection(tasks)
        refreshCount()
    }

    private fun createToolbar(): JPanel = JPanel(FlowLayout(FlowLayout.LEFT, 6, 4)).apply {
        searchField.emptyText.text = VariantHubBundle.message("ui.search.placeholder")
        searchField.preferredSize = Dimension(220, searchField.preferredSize.height)
        searchField.document.addDocumentListener(object : DocumentListener {
            override fun insertUpdate(e: DocumentEvent) = applyFilter()
            override fun removeUpdate(e: DocumentEvent) = applyFilter()
            override fun changedUpdate(e: DocumentEvent) = applyFilter()
        })
        add(searchField)
        refreshAppCombo()
        add(appCombo)
        add(JButton(VariantHubBundle.message("ui.action.selectApp")).apply {
            addActionListener { selectCurrentApp() }
        })
        add(JButton(VariantHubBundle.message("ui.action.selectAll")).apply {
            addActionListener { tableModel.selectAllVisible(true); refreshCount() }
        })
        add(JButton(VariantHubBundle.message("ui.action.selectNone")).apply {
            addActionListener { tableModel.selectAllVisible(false); refreshCount() }
        })
        add(JButton(VariantHubBundle.message("ui.action.refresh")).apply {
            addActionListener { refreshFromModel() }
        })
    }

    /** 刷新按钮：重新读取 Android 模型（新加 flavor / 重新 Sync 后需要）。 */
    private fun refreshFromModel() {
        val fresh = runCatching { refreshDiscovery() }.getOrNull()
        if (fresh == null) {
            applyFilter()
            return
        }
        apps = fresh.apps
        tableModel = AppVariantTableModel(fresh.apps)
        table.model = tableModel
        tableConfigured = false
        configureTable()
        applyFilter()
        refreshCount()
    }

    private fun configureTable() {
        if (tableConfigured) return
        tableConfigured = true
        table.rowHeight = 24
        table.setShowGrid(false)
        table.intercellSpacing = Dimension(0, 0)
        val selectColumn = table.columnModel.getColumn(0)
        selectColumn.maxWidth = 48
        selectColumn.preferredWidth = 48
        selectColumn.cellRenderer = BooleanTableCellRenderer()
        // 只挂 mouseClicked：mousePressed 与 mouseClicked 同时挂会"按下勾上、松开又取消"。
        // 列本身也不可编辑，避免 BooleanTableCellEditor 再翻转一次。
        table.addMouseListener(object : MouseAdapter() {
            override fun mouseClicked(event: MouseEvent) {
                if (event.clickCount != 1) return
                toggleIfSelectColumn(event)
            }
        })
    }

    private fun createEmptyState(discovery: DiscoveryResult): JPanel = JPanel(BorderLayout()).apply {
        border = javax.swing.BorderFactory.createEmptyBorder(16, 16, 16, 16)
        val message = discovery.issues.firstOrNull()?.message
            ?: VariantHubBundle.message("ui.empty.title")
        add(JBLabel(message), BorderLayout.NORTH)
    }

    private fun toggleIfSelectColumn(event: MouseEvent) {
        if (!javax.swing.SwingUtilities.isLeftMouseButton(event)) return
        val row = table.rowAtPoint(event.point)
        val column = table.columnAtPoint(event.point)
        if (row >= 0 && column == 0) {
            tableModel.toggle(table.convertRowIndexToModel(row))
            refreshCount()
        }
    }

    private fun applyFilter() {
        tableModel.filter(searchField.text)
        refreshCount()
    }

    private fun refreshAppCombo() {
        appCombo.removeAllItems()
        apps.forEach { app -> appCombo.addItem(app.moduleName) }
      }

    private fun selectCurrentApp() {
        val index = appCombo.selectedIndex
        val app = apps.getOrNull(index) ?: return
        tableModel.selectApp(app.modulePath, true)
        refreshCount()
    }

    private fun refreshCount() {
        countLabel.text = VariantHubBundle.message("ui.selectedCount", tableModel.selectedCount(), tableModel.totalCount())
        onSelectionChanged(tableModel.selectedCount(), tableModel.totalCount())
    }
}
