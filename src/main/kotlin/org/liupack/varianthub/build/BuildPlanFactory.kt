package org.liupack.varianthub.build

import org.liupack.varianthub.VariantHubBundle
import org.liupack.varianthub.discovery.Issue
import org.liupack.varianthub.discovery.IssueSeverity
import org.liupack.varianthub.model.ReleaseVariant
import org.liupack.varianthub.model.SigningChoice
import org.liupack.varianthub.model.SigningProfile
import org.liupack.varianthub.packaging.NameSanitizer
import org.liupack.varianthub.packaging.NameTemplate
import org.liupack.varianthub.packaging.TemplateResult
import org.liupack.varianthub.packaging.TemplateValues
import org.liupack.varianthub.packaging.UniqueNameAllocator
import org.liupack.varianthub.signing.SecretKeys
import org.liupack.varianthub.signing.SigningInjection
import org.liupack.varianthub.signing.StoredSecret
import org.liupack.varianthub.util.PathUtil
import java.io.File
import java.time.ZonedDateTime

/**
 * 由 UI 选择生成 [BuildPlan]：任务列表、签名注入配置、secrets 内容、zip 与条目名。
 *
 * 纯逻辑：不碰文件系统（storeFile 只做路径解析字符串处理），便于单测。
 *
 * @author LiuPack
 */
object BuildPlanFactory {

    fun create(
        projectName: String,
        selected: List<ReleaseVariant>,
        choices: Map<String, SigningChoice>,
        profiles: List<SigningProfile>,
        passwords: Map<String, StoredSecret>,
        baseDir: File?,
        zipTemplate: String,
        entryTemplate: String,
        now: ZonedDateTime,
        overrideFlavors: Boolean = false,
        /** true 且条目模板未含 "/" 时，自动加 `app/` 前缀。 */
        groupByApp: Boolean = false,
    ): BuildPlanOutcome {
        val issues = mutableListOf<Issue>()
        if (selected.isEmpty()) {
            return BuildPlanOutcome.Rejected(listOf(Issue(IssueSeverity.ERROR, VariantHubBundle.message("validate.noSelection"))))
        }

        val tasks = selected.map { it.assembleTask }.distinct().sorted()
        val injections = mutableListOf<SigningInjection>()
        val secrets = LinkedHashMap<String, String>()

        val byModule = selected.groupBy { it.modulePath.ifBlank { ":" + it.app } }
        for ((modulePath, variants) in byModule) {
            val choice = choices[modulePath] ?: SigningChoice.Project
            if (choice !is SigningChoice.Plugin) continue

            val profile = profiles.firstOrNull { it.id == choice.profileId }
            if (profile == null) {
                issues += Issue(IssueSeverity.ERROR, VariantHubBundle.message("plan.profileMissing", modulePath))
                continue
            }
            if (profile.keyAlias.isBlank()) {
                issues += Issue(IssueSeverity.ERROR, VariantHubBundle.message("plan.aliasMissing", profile.name))
            }
            val secret = passwords[profile.id]
            if (secret?.storePassword.isNullOrEmpty()) {
                issues += Issue(IssueSeverity.ERROR, VariantHubBundle.message("plan.passwordMissing", profile.name))
            }
            injections += SigningInjection(
                modulePath = modulePath,
                storeFile = PathUtil.toUnixSeparators(PathUtil.resolve(baseDir, profile.storeFile)),
                keyAlias = profile.keyAlias,
                v1 = profile.v1,
                v2 = profile.v2,
                overrideFlavors = overrideFlavors,
                storeType = profile.effectiveStoreType,
            )
            secrets[SecretKeys.storePasswordKey(modulePath)] = secret?.storePassword.orEmpty()
            secrets[SecretKeys.keyPasswordKey(modulePath)] = secret?.keyPassword ?: secret?.storePassword.orEmpty()
            if (variants.isEmpty()) continue
        }

        if (issues.any { it.severity == IssueSeverity.ERROR }) {
            return BuildPlanOutcome.Rejected(issues)
        }

        val zipValues = TemplateValues.zip(projectName, selected, now)
        val zipName = when (val rendered = NameTemplate.renderZip(zipTemplate, zipValues)) {
            is TemplateResult.Rendered -> NameSanitizer.sanitize(rendered.text)
            is TemplateResult.UnknownVariables -> {
                issues += Issue(
                    IssueSeverity.ERROR,
                    VariantHubBundle.message(
                        "validate.unknownVariables",
                        rendered.unknown.joinToString(", "),
                        rendered.available.joinToString(", "),
                    ),
                )
                "bundle.zip"
            }
        }

        val allocator = UniqueNameAllocator()
        val entryNames = selected.mapIndexed { index, variant ->
            val values = TemplateValues.entry(variant, index + 1)
            val rendered = when (val result = NameTemplate.renderEntry(entryTemplate, values)) {
                is TemplateResult.Rendered -> result.text
                is TemplateResult.UnknownVariables -> {
                    issues += Issue(
                        IssueSeverity.ERROR,
                        VariantHubBundle.message(
                            "validate.unknownVariables",
                            result.unknown.joinToString(", "),
                            result.available.joinToString(", "),
                        ),
                    )
                    "entry-$index.apk"
                }
            }
            val sanitized = NameSanitizer.sanitizeEntryPath(rendered, maxLength = 180)
            val withLayout = if (groupByApp && !sanitized.contains('/')) variant.app + "/" + sanitized else sanitized
            allocator.allocate(withLayout)
        }

        if (issues.any { it.severity == IssueSeverity.ERROR }) {
            return BuildPlanOutcome.Rejected(issues)
        }
        val allowUnsignedModules = byModule.keys
            .filter { modulePath -> (choices[modulePath] ?: SigningChoice.Project) is SigningChoice.Unsigned }
            .toSet()
        return BuildPlanOutcome.Ready(
            BuildPlan(tasks, injections, secrets, zipName, entryNames, allowUnsignedModules),
        )
    }
}
