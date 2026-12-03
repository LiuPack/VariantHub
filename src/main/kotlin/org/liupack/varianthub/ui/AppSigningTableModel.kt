package org.liupack.varianthub.ui

import org.liupack.varianthub.model.AppTarget
import org.liupack.varianthub.model.SigningChoice
import javax.swing.table.AbstractTableModel

/**
 * 应用 → 签名方式表：每个 app 指定"插件注入（选 profile）/ 复用项目签名 / 允许未签名"。
 *
 * @author LiuPack
 */
class AppSigningTableModel(
    private val apps: List<AppTarget>,
    private val settings: SigningSettings,
    private val modeNames: List<String>,
) : AbstractTableModel() {

    override fun getRowCount(): Int = apps.size

    override fun getColumnCount(): Int = 3

    override fun getColumnName(column: Int): String = COLUMN_NAMES[column]

    override fun isCellEditable(rowIndex: Int, columnIndex: Int): Boolean = columnIndex != 0

    override fun getColumnClass(columnIndex: Int): Class<*> = String::class.java

    override fun getValueAt(rowIndex: Int, columnIndex: Int): Any {
        val app = apps[rowIndex]
        val choice = settings.choiceFor(app.modulePath)
        return when (columnIndex) {
            0 -> app.moduleName
            1 -> modeName(choice)
            2 -> profileName(choice)
            else -> ""
        }
    }

    override fun setValueAt(value: Any?, rowIndex: Int, columnIndex: Int) {
        val app = apps[rowIndex]
        val text = value?.toString() ?: return
        when (columnIndex) {
            1 -> {
                val choice = when (text) {
                    modeNames[0] -> SigningChoice.Plugin(settings.profiles.firstOrNull()?.id ?: "")
                    modeNames[1] -> SigningChoice.Project
                    else -> SigningChoice.Unsigned
                }
                settings.choiceByModule[app.modulePath] = choice
            }
            2 -> {
                val profile = settings.profiles.firstOrNull { it.name == text } ?: return
                settings.choiceByModule[app.modulePath] = SigningChoice.Plugin(profile.id)
            }
        }
        fireTableRowsUpdated(rowIndex, rowIndex)
    }

    fun modeOptions(): List<String> = modeNames

    fun profileOptions(): List<String> = settings.profiles.map { it.name }

    fun refresh() = fireTableDataChanged()

    private fun modeName(choice: SigningChoice): String = when (choice) {
        is SigningChoice.Plugin -> modeNames[0]
        is SigningChoice.Project -> modeNames[1]
        is SigningChoice.Unsigned -> modeNames[2]
    }

    private fun profileName(choice: SigningChoice): String = when (choice) {
        is SigningChoice.Plugin -> settings.profileById(choice.profileId)?.name ?: ""
        else -> ""
    }

    private companion object {
        val COLUMN_NAMES: List<String> = listOf(
            org.liupack.varianthub.VariantHubBundle.message("table.signing.app"),
            org.liupack.varianthub.VariantHubBundle.message("table.signing.mode"),
            org.liupack.varianthub.VariantHubBundle.message("table.signing.profile"),
        )
    }
}
