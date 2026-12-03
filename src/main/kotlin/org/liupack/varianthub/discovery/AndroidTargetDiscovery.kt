package org.liupack.varianthub.discovery

import com.intellij.openapi.project.Project
import org.liupack.varianthub.VariantHubBundle
import org.liupack.varianthub.model.AppTarget

/**
 * 发现入口：读取模块快照，映射为可构建的 app 列表，并给出降级提示。
 *
 * 不抛异常、不静默降级：模型缺失 / 无 app / 无 release 变体一律转成 [Issue]。
 * 同一个 Gradle 工程的多个源集模块（`.main` / `.unitTest` / `.androidTest`）按路径去重。
 *
 * @author LiuPack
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
            .groupBy { it.modulePath }
            .map { (_, group) -> pickBest(group) }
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
                modulePath = raw.modulePath,
                moduleName = raw.moduleName,
                variants = variants,
                existingSigningNames = raw.signingConfigNames,
                projectSigningConfigs = raw.signingConfigs.mapNotNull { config ->
                    val storeFile = config.storeFile?.trim().orEmpty()
                    if (storeFile.isEmpty()) {
                        null
                    } else {
                        org.liupack.varianthub.model.ProjectSigningConfig(
                            name = config.name,
                            storeFile = storeFile,
                            keyAlias = config.keyAlias.orEmpty(),
                        )
                    }
                },
            )
        }

        if (targets.isEmpty()) {
            issues += Issue(IssueSeverity.WARNING, VariantHubBundle.message("discovery.syncHint"))
        }
        return DiscoveryResult(apps = targets, issues = issues)
    }

    /** 同一 Gradle 路径下优先保留变体最多的模块，其次优先不带源集后缀的工程模块。 */
    private fun pickBest(group: List<RawModule>): RawModule {
        if (group.size == 1) return group.single()
        return group.sortedWith(
            compareByDescending<RawModule> { ReleaseVariantMapper.releaseVariants(it).size }
                .thenBy { it.ideModuleName.count { ch -> ch == '.' } }
                .thenBy { it.ideModuleName },
        ).first()
    }

    companion object {
        fun forProject(project: Project): AndroidTargetDiscovery =
            AndroidTargetDiscovery(SyncedAndroidModelReader(project))
    }
}
