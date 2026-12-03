package org.liupack.varianthub.ui

import com.intellij.openapi.fileChooser.FileChooser
import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.project.Project
import com.intellij.ui.JBColor
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBList
import com.intellij.ui.components.JBPasswordField
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextField
import com.intellij.ui.table.JBTable
import com.intellij.util.ui.FormBuilder
import org.liupack.varianthub.VariantHubBundle
import org.liupack.varianthub.discovery.DiscoveryResult
import org.liupack.varianthub.model.SigningChoice
import org.liupack.varianthub.model.SigningProfile
import org.liupack.varianthub.signing.ProjectSigningImporter
import org.liupack.varianthub.signing.SigningCheck
import org.liupack.varianthub.signing.SigningProfileValidator
import org.liupack.varianthub.signing.SigningValidationInput
import org.liupack.varianthub.signing.StoredSecret
import org.liupack.varianthub.util.PathUtil
import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.FlowLayout
import java.nio.file.Path
import java.util.UUID
import javax.swing.DefaultCellEditor
import javax.swing.DefaultListModel
import javax.swing.JButton
import javax.swing.JCheckBox
import javax.swing.JComboBox
import javax.swing.JList
import javax.swing.JPanel
import javax.swing.JSplitPane
import javax.swing.event.DocumentEvent
import javax.swing.event.DocumentListener

/**
 * 签名页：profile 增删改复制、keystore 表单、测试签名，以及 app → 签名方式表。
 *
 * @author LiuPack
 */
class SigningPanel(
    private val project: Project,
    private val discovery: DiscoveryResult,
    private val settings: SigningSettings,
    private val onChanged: () -> Unit,
) : JPanel(BorderLayout()) {

    private val nameField = JBTextField()
    private val keystoreField = JBTextField()
    private val storeTypeCombo = JComboBox(arrayOf(SigningProfile.STORE_TYPE_AUTO, "JKS", "PKCS12"))
    private val aliasField = JBTextField()
    private val storePasswordField = JBPasswordField()
    private val keyPasswordField = JBPasswordField()
    private val rememberCheck = JCheckBox(VariantHubBundle.message("signing.rememberPassword"))
    private val v1Check = JCheckBox(VariantHubBundle.message("signing.v1"))
    private val v2Check = JCheckBox(VariantHubBundle.message("signing.v2"))
    private val resultLabel = JBLabel()
    private val listModel = DefaultListModel<SigningProfile>()
    private val profileList = JBList(listModel)
    private val appTable = JBTable()

    private var current: SigningProfile? = null
    private var loading = false

    init {
        settings.profiles.forEach { listModel.addElement(it) }
        if (listModel.size > 0) {
            profileList.selectedIndex = 0
            loadProfile(listModel.getElementAt(0))
        }
        profileList.cellRenderer = object : javax.swing.DefaultListCellRenderer() {
            override fun getListCellRendererComponent(
                list: JList<*>?,
                value: Any?,
                index: Int,
                isSelected: Boolean,
                cellHasFocus: Boolean,
            ): java.awt.Component {
                val profile = value as? SigningProfile
                val label = profile?.name?.takeIf { it.isNotBlank() }
                    ?: VariantHubBundle.message("signing.unnamedProfile")
                return super.getListCellRendererComponent(list, label, index, isSelected, cellHasFocus)
            }
        }
        profileList.addListSelectionListener { event ->
            if (!event.valueIsAdjusting) {
                val selected = profileList.selectedValue
                if (selected != null && selected.id != current?.id) loadProfile(selected)
            }
        }
        watchEdits()
        add(createContent(), BorderLayout.CENTER)
        ensureChoices()
        refreshAppTable()
    }

    private fun createContent(): JPanel = JPanel(BorderLayout()).apply {
        border = javax.swing.BorderFactory.createEmptyBorder(8, 8, 8, 8)
        val split = JSplitPane(JSplitPane.VERTICAL_SPLIT, createProfileArea(), createAppSigningArea())
        split.resizeWeight = 0.72
        split.border = null
        add(split, BorderLayout.CENTER)
    }

    private fun createProfileArea(): JPanel = JPanel(BorderLayout()).apply {
        add(JBScrollPane(profileList).apply { preferredSize = Dimension(220, 300) }, BorderLayout.WEST)
        add(createProfileForm(), BorderLayout.CENTER)
        add(createProfileToolbar(), BorderLayout.SOUTH)
    }

    private fun createProfileToolbar(): JPanel = JPanel(FlowLayout(FlowLayout.LEFT, 6, 4)).apply {
        add(JButton(VariantHubBundle.message("signing.add")).apply { addActionListener { addProfile() } })
        add(JButton(VariantHubBundle.message("signing.duplicate")).apply { addActionListener { duplicateProfile() } })
        add(JButton(VariantHubBundle.message("signing.remove")).apply { addActionListener { removeProfile() } })
        add(JButton(VariantHubBundle.message("signing.importProject")).apply { addActionListener { importFromProject() } })
        add(JButton(VariantHubBundle.message("signing.test")).apply { addActionListener { testSignature() } })
        add(resultLabel)
    }

    private fun createProfileForm(): JPanel = FormBuilder.createFormBuilder()
        .addLabeledComponent(JBLabel(VariantHubBundle.message("signing.name")), nameField)
        .addLabeledComponent(JBLabel(VariantHubBundle.message("signing.keystore")), createKeystoreRow())
        .addLabeledComponent(JBLabel(VariantHubBundle.message("signing.storeType")), storeTypeCombo)
        .addLabeledComponent(JBLabel(VariantHubBundle.message("signing.alias")), aliasField)
        .addLabeledComponent(JBLabel(VariantHubBundle.message("signing.storePassword")), storePasswordField)
        .addLabeledComponent(JBLabel(VariantHubBundle.message("signing.keyPassword")), keyPasswordField)
        .addComponent(rememberCheck)
        .addComponent(v1Check)
        .addComponent(v2Check)
        .panel.apply { border = javax.swing.BorderFactory.createEmptyBorder(8, 8, 8, 8) }

    private fun createKeystoreRow(): JPanel = JPanel(BorderLayout()).apply {
        add(keystoreField, BorderLayout.CENTER)
        add(
            JButton(VariantHubBundle.message("signing.browse")).apply { addActionListener { browseKeystore() } },
            BorderLayout.EAST,
        )
    }

    private fun createAppSigningArea(): JPanel = JPanel(BorderLayout()).apply {
        add(JBLabel(VariantHubBundle.message("signing.perApp")), BorderLayout.NORTH)
        appTable.rowHeight = 24
        add(JBScrollPane(appTable), BorderLayout.CENTER)
    }

    private fun watchEdits() {
        val documentWatcher = object : DocumentListener {
            override fun insertUpdate(e: DocumentEvent) = commit()
            override fun removeUpdate(e: DocumentEvent) = commit()
            override fun changedUpdate(e: DocumentEvent) = commit()
        }
        nameField.document.addDocumentListener(documentWatcher)
        keystoreField.document.addDocumentListener(documentWatcher)
        aliasField.document.addDocumentListener(documentWatcher)
        storePasswordField.document.addDocumentListener(documentWatcher)
        keyPasswordField.document.addDocumentListener(documentWatcher)
        storeTypeCombo.addActionListener { commit() }
        rememberCheck.addActionListener { commit() }
        v1Check.addActionListener { commit() }
        v2Check.addActionListener { commit() }
    }

    private fun modeOptions(): List<String> = listOf(
        VariantHubBundle.message("signing.mode.plugin"),
        VariantHubBundle.message("signing.mode.project"),
        VariantHubBundle.message("signing.mode.unsigned"),
    )

    private fun ensureChoices() {
        discovery.apps.forEach { app ->
            if (!settings.choiceByModule.containsKey(app.modulePath)) {
                settings.choiceByModule[app.modulePath] = SigningChoice.Project
            }
        }
    }

    fun refreshAppTable() {
        val model = AppSigningTableModel(discovery.apps, settings, modeOptions())
        appTable.model = model
        appTable.columnModel.getColumn(1).cellEditor = DefaultCellEditor(JComboBox(modeOptions().toTypedArray()))
        appTable.columnModel.getColumn(2).cellEditor = DefaultCellEditor(JComboBox(model.profileOptions().toTypedArray()))
    }

    private fun loadProfile(profile: SigningProfile) {
        current = profile
        loading = true
        nameField.text = profile.name
        keystoreField.text = profile.storeFile
        storeTypeCombo.selectedItem = profile.storeType
        aliasField.text = profile.keyAlias
        rememberCheck.isSelected = profile.rememberPassword
        v1Check.isSelected = profile.v1
        v2Check.isSelected = profile.v2
        val secret = settings.passwordByProfile[profile.id]
        storePasswordField.text = secret?.storePassword.orEmpty()
        keyPasswordField.text = secret?.keyPassword.orEmpty()
        resultLabel.text = ""
        loading = false
    }

    private fun commit() {
        if (loading) return
        val profile = current ?: return
        val updated = profile.copy(
            name = nameField.text.trim().ifBlank { profile.name },
            storeFile = keystoreField.text.trim(),
            storeType = storeTypeCombo.selectedItem?.toString() ?: SigningProfile.STORE_TYPE_AUTO,
            keyAlias = aliasField.text.trim(),
            v1 = v1Check.isSelected,
            v2 = v2Check.isSelected,
            rememberPassword = rememberCheck.isSelected,
        )
        val index = settings.profiles.indexOfFirst { it.id == updated.id }
        if (index >= 0) {
            settings.profiles[index] = updated
            listModel.set(index, updated)
            current = updated
        }
        settings.passwordByProfile[updated.id] = StoredSecret(
            storePassword = String(storePasswordField.password).ifBlank { null },
            keyPassword = String(keyPasswordField.password).ifBlank { null },
        )
        refreshAppTable()
        onChanged()
    }

    private fun addProfile() {
        val profile = SigningProfile.create(VariantHubBundle.message("signing.newProfileName"))
        settings.profiles += profile
        listModel.addElement(profile)
        profileList.selectedIndex = listModel.size - 1
        loadProfile(profile)
        refreshAppTable()
        onChanged()
    }

    private fun duplicateProfile() {
        val selected = profileList.selectedValue ?: return
        val copy = selected.copy(id = UUID.randomUUID().toString(), name = selected.name + "-copy")
        settings.profiles += copy
        listModel.addElement(copy)
        profileList.selectedIndex = listModel.size - 1
        settings.passwordByProfile[copy.id] = settings.passwordByProfile[selected.id] ?: StoredSecret(null, null)
        loadProfile(copy)
        refreshAppTable()
        onChanged()
    }

    /** 从工程已有的 signingConfig 导入（只导路径与 alias，不含口令）。 */
    private fun importFromProject() {
        val imported = ProjectSigningImporter.importFrom(discovery.apps)
            .filter { profile -> settings.profiles.none { it.name == profile.name } }
        if (imported.isEmpty()) {
            resultLabel.foreground = JBColor.foreground()
            resultLabel.text = VariantHubBundle.message("signing.importEmpty")
            return
        }
        imported.forEach { profile ->
            settings.profiles += profile
            listModel.addElement(profile)
        }
        val last = imported.last()
        profileList.selectedIndex = listModel.size - 1
        loadProfile(last)
        refreshAppTable()
        resultLabel.foreground = JBColor.foreground()
        resultLabel.text = VariantHubBundle.message("signing.imported", imported.size)
        onChanged()
    }

    private fun removeProfile() {
        val selected = profileList.selectedValue ?: return
        settings.profiles.removeAll { it.id == selected.id }
        settings.passwordByProfile.remove(selected.id)
        val index = listModel.indexOf(selected)
        if (index >= 0) listModel.remove(index)
        current = null
        refreshAppTable()
        onChanged()
    }

    private fun browseKeystore() {
        val descriptor = FileChooserDescriptorFactory.createSingleFileDescriptor()
        val chosen = FileChooser.chooseFile(descriptor, project, null) ?: return
        keystoreField.text = Path.of(chosen.path).toString()
        commit()
    }

    private fun testSignature() {
        val profile = current ?: return
        val secret = settings.passwordByProfile[profile.id]
        val base = project.basePath?.let { Path.of(it).toFile() }
        val resolved = PathUtil.resolve(base, profile.storeFile)
        val check = SigningProfileValidator.validate(
            SigningValidationInput(
                storeFile = resolved.absolutePath,
                storeType = profile.storeType,
                keyAlias = profile.keyAlias,
                storePassword = secret?.storePassword,
                keyPassword = secret?.keyPassword,
            ),
        )
        when (check) {
            is SigningCheck.Valid -> {
                if (check.certificate.expiresSoon) {
                    resultLabel.foreground = JBColor.ORANGE
                    resultLabel.text = VariantHubBundle.message(
                        "signing.testExpiring",
                        check.storeType,
                        check.certificate.subject,
                        check.certificate.daysUntilExpiry?.toString() ?: "?",
                    )
                } else {
                    resultLabel.foreground = JBColor.GREEN
                    resultLabel.text = VariantHubBundle.message(
                        "signing.testOk",
                        check.storeType,
                        check.certificate.subject,
                        check.certificate.daysUntilExpiry?.toString() ?: "?",
                    )
                }
            }
            is SigningCheck.Invalid -> {
                resultLabel.foreground = JBColor.RED
                resultLabel.text = VariantHubBundle.message("signing.testFailed", check.failure.name, check.detail)
            }
        }
    }

    fun profiles(): List<SigningProfile> = settings.profiles.toList()
}
