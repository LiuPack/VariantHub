package org.liupack.varianthub.ui

import com.intellij.openapi.fileChooser.FileChooser
import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.project.Project
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBTextField
import com.intellij.util.ui.FormBuilder
import org.liupack.varianthub.VariantHubBundle
import org.liupack.varianthub.model.ReleaseVariant
import org.liupack.varianthub.model.ZipCompression
import org.liupack.varianthub.packaging.NameTemplate
import org.liupack.varianthub.packaging.TemplateResult
import org.liupack.varianthub.packaging.TemplateValues
import java.awt.BorderLayout
import java.awt.FlowLayout
import java.nio.file.Path
import java.time.ZonedDateTime
import javax.swing.JButton
import javax.swing.JCheckBox
import javax.swing.JComboBox
import javax.swing.JPanel
import javax.swing.event.DocumentEvent
import javax.swing.event.DocumentListener

/**
 * 输出与打包页：名称模板 + 实时预览、输出目录、打包选项。
 *
 * @author LiuPack
 */
class OutputPanel(
    private val project: Project,
    private val settings: BuildOutputSettings,
    private val projectName: String,
    private val selection: () -> List<ReleaseVariant>,
    private val onChanged: () -> Unit,
) : JPanel(BorderLayout()) {

    private val zipField = JBTextField(settings.zipNameTemplate)
    private val entryField = JBTextField(settings.entryNameTemplate)
    private val outputDirField = JBTextField(settings.outputDir)
    private val zipPreview = JBLabel()
    private val entryPreview = JBLabel()
    private val continueCheck = JCheckBox(VariantHubBundle.message("ui.output.continueOnFailure"), settings.continueOnFailure)
    private val partialCheck = JCheckBox(VariantHubBundle.message("ui.output.packPartial"), settings.packPartial)
    private val groupByAppCheck = JCheckBox(VariantHubBundle.message("ui.output.groupByApp"), settings.groupByApp)
    private val verifySignaturesCheck = JCheckBox(VariantHubBundle.message("ui.output.verifySignatures"), settings.verifySignatures)
    private val mappingsCheck = JCheckBox(VariantHubBundle.message("ui.output.mappings"), settings.includeMappings)
    private val checksumsCheck = JCheckBox(VariantHubBundle.message("ui.output.checksums"), settings.includeChecksums)
    private val compressionCombo = JComboBox(ZipCompression.values()).apply { selectedItem = settings.compression }
    private val offlineCheck = JCheckBox(VariantHubBundle.message("ui.output.offline"), settings.offline)
    private val extraArgsField = JBTextField(settings.extraGradleArgs)

    init {
        add(createForm(), BorderLayout.NORTH)
        zipField.document.addDocumentListener(watch(zipField) { settings.zipNameTemplate = it })
        entryField.document.addDocumentListener(watch(entryField) { settings.entryNameTemplate = it })
        outputDirField.document.addDocumentListener(watch(outputDirField) { settings.outputDir = it })
        extraArgsField.document.addDocumentListener(watch(extraArgsField) { settings.extraGradleArgs = it })
        continueCheck.addActionListener { settings.continueOnFailure = continueCheck.isSelected; onChanged() }
        partialCheck.addActionListener { settings.packPartial = partialCheck.isSelected; onChanged() }
        groupByAppCheck.addActionListener { settings.groupByApp = groupByAppCheck.isSelected; onChanged() }
        verifySignaturesCheck.addActionListener { settings.verifySignatures = verifySignaturesCheck.isSelected; onChanged() }
        mappingsCheck.addActionListener { settings.includeMappings = mappingsCheck.isSelected; onChanged() }
        checksumsCheck.addActionListener { settings.includeChecksums = checksumsCheck.isSelected; onChanged() }
        offlineCheck.addActionListener { settings.offline = offlineCheck.isSelected; onChanged() }
        compressionCombo.addActionListener {
            settings.compression = compressionCombo.selectedItem as ZipCompression
            onChanged()
        }
        updatePreviews()
    }

    fun updatePreviews() {
        val selected = selection()
        val now = ZonedDateTime.now()
        val zipValues = TemplateValues.zip(projectName, selected, now)
        zipPreview.text = when (val rendered = NameTemplate.renderZip(settings.zipNameTemplate, zipValues)) {
            is TemplateResult.Rendered -> VariantHubBundle.message("ui.output.preview", rendered.text)
            is TemplateResult.UnknownVariables ->
                VariantHubBundle.message("ui.output.unknownVars", rendered.unknown.joinToString(", "))
        }
        val first = selected.firstOrNull()
        entryPreview.text = if (first == null) {
            VariantHubBundle.message("ui.output.entryExampleEmpty")
        } else {
            when (val rendered = NameTemplate.renderEntry(settings.entryNameTemplate, TemplateValues.entry(first, 1))) {
                is TemplateResult.Rendered -> VariantHubBundle.message("ui.output.entryExample", rendered.text)
                is TemplateResult.UnknownVariables ->
                    VariantHubBundle.message("ui.output.unknownVars", rendered.unknown.joinToString(", "))
            }
        }
    }

    private fun createForm(): JPanel = FormBuilder.createFormBuilder()
        .addLabeledComponent(JBLabel(VariantHubBundle.message("ui.output.zipTemplate")), zipField)
        .addComponent(zipPreview)
        .addLabeledComponent(JBLabel(VariantHubBundle.message("ui.output.entryTemplate")), entryField)
        .addComponent(entryPreview)
        .addLabeledComponent(JBLabel(VariantHubBundle.message("ui.output.outputDir")), createOutputDirRow())
        .addComponent(continueCheck)
        .addComponent(partialCheck)
        .addComponent(groupByAppCheck)
        .addComponent(verifySignaturesCheck)
        .addComponent(mappingsCheck)
        .addComponent(checksumsCheck)
        .addLabeledComponent(JBLabel(VariantHubBundle.message("ui.output.compression")), compressionCombo)
        .addComponent(offlineCheck)
        .addLabeledComponent(JBLabel(VariantHubBundle.message("ui.output.extraArgs")), extraArgsField)
        .panel.apply { border = javax.swing.BorderFactory.createEmptyBorder(12, 12, 12, 12) }

    private fun createOutputDirRow(): JPanel = JPanel(BorderLayout()).apply {
        add(outputDirField, BorderLayout.CENTER)
        add(
            JPanel(FlowLayout(FlowLayout.LEFT, 4, 0)).apply {
                add(JButton(VariantHubBundle.message("ui.output.browse")).apply {
                    addActionListener { browseOutputDir() }
                })
            },
            BorderLayout.EAST,
        )
    }

    private fun browseOutputDir() {
        val descriptor = FileChooserDescriptorFactory.createSingleFolderDescriptor()
        val chosen = FileChooser.chooseFile(descriptor, project, null) ?: return
        outputDirField.text = Path.of(chosen.path).toString()
    }

    /** 文本变更 → 写回设置 → 刷新预览 → 通知外部校验。 */
    private fun watch(field: JBTextField, apply: (String) -> Unit) = object : DocumentListener {
        override fun insertUpdate(e: DocumentEvent) = changed(field.text)
        override fun removeUpdate(e: DocumentEvent) = changed(field.text)
        override fun changedUpdate(e: DocumentEvent) = changed(field.text)

        private fun changed(text: String) {
            apply(text)
            updatePreviews()
            onChanged()
        }
    }
}
