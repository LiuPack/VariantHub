package org.liupack.varianthub.discovery

import com.android.tools.idea.gradle.model.IdeAndroidProjectType
import com.android.tools.idea.gradle.model.IdeVariantCore
import com.android.tools.idea.gradle.project.model.GradleAndroidModel
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.module.Module
import com.intellij.openapi.module.ModuleManager
import com.intellij.openapi.project.Project

/**
 * 生产实现：[AndroidModelReader] 的唯一实现，也是插件里唯一接触
 * `com.android.tools.idea.*` 内部 API 的类 —— IDE 升级时只需改这里。
 *
 * 注意两处实测坑：
 * 1. 一个 Gradle 工程会拆出 `.main` / `.unitTest` / `.androidTest` 等源集模块，
 *    Gradle 路径相同，由 [AndroidTargetDiscovery] 去重；
 * 2. `GradleAndroidModel.getVariants()` 实测只返回 1 个（当前选中）变体，
 *    完整列表在 `IdeAndroidProject.coreVariants`，见 [VariantSourceSelector]。
 *
 * @author LiuPack
 */
class SyncedAndroidModelReader(private val project: Project) : AndroidModelReader {

    private val log = Logger.getInstance(SyncedAndroidModelReader::class.java)

    override fun read(): List<RawModule> =
        ModuleManager.getInstance(project).modules.mapNotNull { module -> readModule(module) }

    private fun readModule(module: Module): RawModule? {
        val model = GradleAndroidModel.get(module) ?: return null
        val androidProject = model.androidProject
        val gradlePath = ReleaseVariantMapper.normalizeModulePath(androidProject.projectPath.projectPath)
        val ideVariants = model.variants
        val coreVariants = androidProject.coreVariants
        val variants: List<IdeVariantCore> =
            VariantSourceSelector.select(ideVariants, coreVariants.toList())
        val kind = androidProject.projectType.toKind()

        log.info(
            "VariantHub model: module=${module.name} kind=$kind path=$gradlePath " +
                "ideVariants=${ideVariants.size} coreVariants=${coreVariants.size} " +
                "selected=${model.selectedVariantName}",
        )

        return RawModule(
            modulePath = gradlePath,
            moduleName = gradlePath.substringAfterLast(':').ifBlank { module.name },
            ideModuleName = module.name,
            kind = kind,
            signingConfigNames = androidProject.signingConfigs.map { it.name }.sorted(),
            signingConfigs = androidProject.signingConfigs.map { config ->
                RawSigningConfig(
                    name = config.name,
                    storeFile = config.storeFile?.absolutePath,
                    keyAlias = config.keyAlias,
                )
            },
            buildFolder = androidProject.buildFolder,
            variants = variants.map { it.toRawVariant() },
        )
    }

    private fun IdeAndroidProjectType.toKind(): RawModuleKind = when (this) {
        IdeAndroidProjectType.PROJECT_TYPE_APP -> RawModuleKind.APPLICATION
        IdeAndroidProjectType.PROJECT_TYPE_LIBRARY,
        IdeAndroidProjectType.PROJECT_TYPE_FUSED_LIBRARY,
        IdeAndroidProjectType.PROJECT_TYPE_DYNAMIC_FEATURE,
        -> RawModuleKind.LIBRARY
        else -> RawModuleKind.OTHER
    }

    private fun IdeVariantCore.toRawVariant(): RawVariant {
        val artifact = mainArtifact
        return RawVariant(
            name = name,
            buildType = buildType,
            productFlavors = productFlavors,
            displayName = displayName,
            assembleTaskName = artifact.buildInformation.assembleTaskName,
            applicationId = artifact.applicationId.orEmpty(),
            versionName = versionNameWithSuffix.orEmpty(),
            versionCode = versionCode,
            signedByProject = artifact.isSigned,
        )
    }
}
