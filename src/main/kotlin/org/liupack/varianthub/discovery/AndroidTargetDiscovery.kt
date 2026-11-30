package org.liupack.varianthub.discovery

import com.intellij.openapi.project.Project
import org.liupack.varianthub.VariantHubBundle
import org.liupack.varianthub.model.AppTarget

/**
 * 发现入口：读取模块快照，映射为可构建的 app 列表，并给出降级提示。
 *
 * 不抛异常、不静默降级：模型缺失 / 无 app / 无 release 变体一律转成 [Issue]。
 */
class AndroidTargetDiscovery(private val reader: AndroidModelReader) {

    fun discover(): DiscoveryResult {
        val modules = reader.read()
        if (modules.isEmpty()) {
            return DiscoveryResult(
                apps = emptyList(),
                issues = listOf(Issue(IssueSeverity.ERROR, VariantHubBundle.message("discovery.noModel"))),
            )
        }

        val appModules = modules
            .filter { it.kind == RawModuleKind.APPLICATION }
            .sortedBy { it.moduleName.lowercase() }
        if (appModules.isEmpty()) {
            return DiscoveryResult(
                apps = emptyList(),
                issues = listOf(Issue(IssueSeverity.ERROR, VariantHubBundle.message("discovery.noApplication"))),
            )
        }

        val issues = mutableListOf<Issue>()
        val targets = mutableListOf<AppTarget>()
        for (raw in appModules) {
            if (raw.buildFolder == null) {
                issues += Issue(
                    IssueSeverity.WARNING,
                    VariantHubBundle.message("discovery.missingBuildFolder", raw.moduleName),
                )
                continue
            }
            val variants = ReleaseVariantMapper.releaseVariants(raw)
            if (variants.isEmpty()) {
                issues += Issue(
                    IssueSeverity.WARNING,
                    VariantHubBundle.message("discovery.noReleaseVariant", raw.moduleName),
                )
                continue
            }
            targets += AppTarget(
                modulePath = ReleaseVariantMapper.normalizeModulePath(raw.modulePath),
                moduleName = raw.moduleName,
                variants = variants,
                existingSigningNames = raw.signingConfigNames,
            )
        }
        return DiscoveryResult(apps = targets, issues = issues)
    }

    companion object {
        fun forProject(project: Project): AndroidTargetDiscovery =
            AndroidTargetDiscovery(SyncedAndroidModelReader(project))
    }
}