package org.liupack.varianthub.validation

import org.liupack.varianthub.VariantHubBundle
import org.liupack.varianthub.discovery.Issue
import org.liupack.varianthub.discovery.IssueSeverity
import org.liupack.varianthub.packaging.NameTemplate
import org.liupack.varianthub.packaging.TemplateResult
import org.liupack.varianthub.packaging.TemplateValues
import java.nio.file.Files

/**
 * 构建前校验：选择、输出目录、模板变量、条目重名。
 *
 * @author LiuPack
 */
object BatchBuildValidator {

    fun validate(request: ValidationRequest): ValidationResult {
        val issues = mutableListOf<Issue>()

        if (request.selected.isEmpty()) {
            issues += Issue(IssueSeverity.ERROR, VariantHubBundle.message("validate.noSelection"))
        }

        validateOutputDir(request, issues)
        validateZipTemplate(request, issues)

        val zipValues = TemplateValues.zip(request.projectName, request.selected, request.now)
        val zipName = when (val rendered = NameTemplate.renderZip(request.zipTemplate, zipValues)) {
            is TemplateResult.Rendered -> rendered.text
            is TemplateResult.UnknownVariables -> null
        }

        val entryNames = mutableListOf<String>()
        var entryTemplateValid = true
        request.selected.forEachIndexed { index, variant ->
            val values = TemplateValues.entry(variant, index + 1)
            when (val rendered = NameTemplate.renderEntry(request.entryTemplate, values)) {
                is TemplateResult.Rendered -> entryNames += rendered.text
                is TemplateResult.UnknownVariables -> {
                    if (entryTemplateValid) {
                        entryTemplateValid = false
                        issues += Issue(
                            IssueSeverity.ERROR,
                            VariantHubBundle.message(
                                "validate.unknownVariables",
                                rendered.unknown.joinToString(", "),
                                rendered.available.joinToString(", "),
                            ),
                        )
                    }
                }
            }
        }

        val duplicates = entryNames.groupingBy { it.lowercase() }.eachCount().filterValues { it > 1 }.keys
        if (duplicates.isNotEmpty()) {
            issues += Issue(
                IssueSeverity.ERROR,
                VariantHubBundle.message("validate.duplicateEntries", duplicates.joinToString(", ")),
            )
        }

        if (request.selected.size > 1 && !request.continueOnFailure) {
            issues += Issue(IssueSeverity.WARNING, VariantHubBundle.message("validate.multiWithoutContinue"))
        }

        if (request.selected.any { it.versionName.isBlank() }) {
            issues += Issue(IssueSeverity.WARNING, VariantHubBundle.message("validate.unknownVersion"))
        }

        return ValidationResult(issues, zipName, entryNames)
    }

    private fun validateOutputDir(request: ValidationRequest, issues: MutableList<Issue>) {
        val dir = request.outputDir
        if (dir.toString().isBlank()) {
            issues += Issue(IssueSeverity.ERROR, VariantHubBundle.message("validate.outputDirEmpty"))
            return
        }
        if (Files.exists(dir) && !Files.isDirectory(dir)) {
            issues += Issue(IssueSeverity.ERROR, VariantHubBundle.message("validate.outputDirNotDirectory", dir.toString()))
            return
        }
        val existing = generateSequence(dir) { it.parent }.firstOrNull { Files.exists(it) }
        if (existing != null && !Files.isWritable(existing)) {
            issues += Issue(IssueSeverity.ERROR, VariantHubBundle.message("validate.outputDirNotWritable", existing.toString()))
        }
    }

    private fun validateZipTemplate(request: ValidationRequest, issues: MutableList<Issue>) {
        val zipValues = TemplateValues.zip(request.projectName, request.selected, request.now)
        val rendered = NameTemplate.renderZip(request.zipTemplate, zipValues)
        if (rendered is TemplateResult.UnknownVariables) {
            issues += Issue(
                IssueSeverity.ERROR,
                VariantHubBundle.message(
                    "validate.unknownVariables",
                    rendered.unknown.joinToString(", "),
                    rendered.available.joinToString(", "),
                ),
            )
        }
    }
}
