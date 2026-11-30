package org.liupack.varianthub.discovery

import com.android.tools.idea.gradle.model.IdeAndroidProjectType
import com.android.tools.idea.gradle.model.IdeVariantCore
import com.android.tools.idea.gradle.project.model.GradleAndroidModel
import com.intellij.openapi.module.Module
import com.intellij.openapi.module.ModuleManager
import com.intellij.openapi.project.Project

/**
 * 生产实现：[AndroidModelReader] 的唯一实现，也是插件里唯一接触
 * `com.android.tools.idea.*` 内部 API 的类 —— IDE 升级时只需改这里。
 */
class SyncedAndroidModelReader(private val project: Project) : AndroidModelReader {

    override fun read(): List<RawModule> =
        ModuleManager.getInstance(project).modules.mapNotNull { module -> readModule(module) }

    private fun readModule(module: Module): RawModule? {
        val model = GradleAndroidModel.get(module) ?: return null
        val androidProject = model.androidProject
        val gradlePath = androidProject.projectPath.projectPath
        return RawModule(
            modulePath = ReleaseVariantMapper.normalizeModulePath(gradlePath),
            moduleName = module.name,
            kind = androidProject.projectType.toKind(),
            signingConfigNames = androidProject.signingConfigs.map { it.name }.sorted(),
            buildFolder = androidProject.buildFolder,
            variants = model.variants.map { it.toRawVariant() },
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
