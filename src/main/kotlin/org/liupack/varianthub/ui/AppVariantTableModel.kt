package org.liupack.varianthub.ui

import com.intellij.openapi.util.text.StringUtil
import org.liupack.varianthub.model.AppTarget
import javax.swing.table.AbstractTableModel

/**
 * 应用与变体表模型：一行 = 一个 release 变体，跨 app 勾选即实现"多选 app + 多选 flavor"。
 *
 * @author LiuPack
 */
class AppVariantTableModel(apps: List<AppTarget>) : AbstractTableModel() {

    private val allRows: List<VariantRow> = apps.flatMap { app ->
        app.variants.map { variant -> VariantRow(app, variant) }
    }
    private var visibleRows: List<VariantRow> = allRows
    private val selected = LinkedHashSet<String>()

    override fun getRowCount(): Int = visibleRows.size

    override fun getColumnCount(): Int = COLUMNS.size

    override fun getColumnName(column: Int): String = COLUMNS[column]

    /**
     * 选择列**不用** JTable 编辑器：否则左键会先被 `BooleanTableCellEditor` 翻转一次、
     * 再被面板的点击处理器翻转一次，等于没变（只有右键生效）。改为由 [AppVariantPanel] 统一处理点击。
     */
    override fun isCellEditable(rowIndex: Int, columnIndex: Int): Boolean = false

    override fun getColumnClass(columnIndex: Int): Class<*> =
        if (columnIndex == COLUMN_SELECT) java.lang.Boolean::class.java else String::class.java

    override fun getValueAt(rowIndex: Int, columnIndex: Int): Any {
        val row = visibleRows[rowIndex]
        return when (columnIndex) {
            COLUMN_SELECT -> isSelected(row)
            COLUMN_APP -> row.variant.app
            COLUMN_VARIANT -> row.variant.displayName.ifBlank { row.variant.name }
            COLUMN_VERSION_NAME -> row.variant.versionName
            COLUMN_SIGNED -> if (row.variant.signedByProject) YES else NO
            COLUMN_SIGNING -> SIGNING_PENDING
            else -> ""
        }
    }

    override fun setValueAt(value: Any?, rowIndex: Int, columnIndex: Int) {
        if (columnIndex == COLUMN_SELECT) {
            setSelected(visibleRows[rowIndex], value == true)
        }
    }

    fun isSelected(row: VariantRow): Boolean = row.key in selected

    fun setSelected(row: VariantRow, selectedNow: Boolean) {
        if (selectedNow) selected.add(row.key) else selected.remove(row.key)
        fireTableRowsUpdated(indexOf(row), indexOf(row))
    }

    fun toggle(rowIndex: Int) {
        val row = visibleRows.getOrNull(rowIndex) ?: return
        setSelected(row, !isSelected(row))
    }

    fun selectAllVisible(selectedNow: Boolean) {
        visibleRows.forEach { row ->
            if (selectedNow) selected.add(row.key) else selected.remove(row.key)
        }
        fireTableDataChanged()
    }

    /** 搜索：按应用名 / 变体名 / flavor 过滤，忽略大小写。 */
    fun filter(query: String) {
        val trimmed = query.trim()
        visibleRows = if (trimmed.isEmpty()) {
            allRows
        } else {
            allRows.filter { row ->
                StringUtil.containsIgnoreCase(row.variant.app, trimmed) ||
                    StringUtil.containsIgnoreCase(row.variant.name, trimmed) ||
                    StringUtil.containsIgnoreCase(row.variant.displayName, trimmed) ||
                    row.variant.flavors.any { StringUtil.containsIgnoreCase(it, trimmed) }
            }
        }
        fireTableDataChanged()
    }

    /** 恢复上次选择：只接收仍然存在的变体键。 */
    fun applySelection(tasks: Set<String>) {
        selected.clear()
        allRows.forEach { row ->
            if (row.key in tasks) selected.add(row.key)
        }
        fireTableDataChanged()
    }

    /** 按 app 批量勾选/取消（模块路径精确匹配）。 */
    fun selectApp(modulePath: String, selectedNow: Boolean) {
        allRows.filter { it.app.modulePath == modulePath }.forEach { row ->
            if (selectedNow) selected.add(row.key) else selected.remove(row.key)
        }
        fireTableDataChanged()
    }

    fun selectedCount(): Int = selected.size

    fun totalCount(): Int = allRows.size

    /** 已选变体（按表内顺序）。 */
    fun selectedRows(): List<VariantRow> = allRows.filter { isSelected(it) }

    private fun indexOf(row: VariantRow): Int = visibleRows.indexOf(row).takeIf { it >= 0 } ?: 0

    private companion object {
        val YES: String = org.liupack.varianthub.VariantHubBundle.message("table.variant.yes")
        val NO: String = org.liupack.varianthub.VariantHubBundle.message("table.variant.no")
        val SIGNING_PENDING: String = org.liupack.varianthub.VariantHubBundle.message("table.variant.pending")
        const val COLUMN_SELECT = 0
        const val COLUMN_APP = 1
        const val COLUMN_VARIANT = 2
        const val COLUMN_VERSION_NAME = 3
        const val COLUMN_SIGNED = 4
        const val COLUMN_SIGNING = 5
        val COLUMNS: List<String> = listOf(
            org.liupack.varianthub.VariantHubBundle.message("table.variant.select"),
            org.liupack.varianthub.VariantHubBundle.message("table.variant.app"),
            org.liupack.varianthub.VariantHubBundle.message("table.variant.variant"),
            org.liupack.varianthub.VariantHubBundle.message("table.variant.versionName"),
            org.liupack.varianthub.VariantHubBundle.message("table.variant.signed"),
            org.liupack.varianthub.VariantHubBundle.message("table.variant.signingMode"),
        )
    }
}
