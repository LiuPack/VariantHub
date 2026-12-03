package org.liupack.varianthub.settings

import org.liupack.varianthub.discovery.DiscoveryResult
import org.liupack.varianthub.model.SigningChoice
import org.liupack.varianthub.model.SigningProfile
import org.liupack.varianthub.model.ZipCompression
import org.liupack.varianthub.ui.BuildOutputSettings
import org.liupack.varianthub.ui.SigningSettings

/**
 * XML 状态与 UI 状态之间的纯映射（不碰 PasswordSafe，可单测）。
 *
 * @author LiuPack
 */
object SettingsMapper {

    fun read(
        state: VariantHubSettings.Snapshot,
        discovery: DiscoveryResult,
        output: BuildOutputSettings,
        signing: SigningSettings,
    ) {
        output.zipNameTemplate = state.zipNameTemplate.ifBlank { VariantHubSettings.DEFAULT_ZIP_TEMPLATE }
        output.entryNameTemplate = state.entryNameTemplate.ifBlank { VariantHubSettings.DEFAULT_ENTRY_TEMPLATE }
        output.outputDir = state.outputDir
        output.continueOnFailure = state.continueOnFailure
        output.packPartial = state.packPartial
        output.groupByApp = state.groupByApp
        output.verifySignatures = state.verifySignatures
        output.includeMappings = state.includeMappings
        output.includeChecksums = state.includeChecksums
        output.compression = runCatching { ZipCompression.valueOf(state.compression) }
            .getOrDefault(ZipCompression.STORED)
        output.offline = state.offline
        output.extraGradleArgs = state.extraGradleArgs

        signing.profiles.clear()
        state.profiles
            .filter { it.id.isNotBlank() }
            .forEach { signing.profiles += it.toModel() }

        signing.choiceByModule.clear()
        val knownModules = discovery.apps.map { it.modulePath }.toSet()
        state.appSigning
            .filter { it.modulePath in knownModules }
            .forEach { entry ->
                signing.choiceByModule[entry.modulePath] = entry.toChoice()
            }
    }

    fun write(
        state: VariantHubSettings.Snapshot,
        output: BuildOutputSettings,
        signing: SigningSettings,
        selectedTasks: Set<String>,
        discovery: DiscoveryResult,
    ) {
        state.zipNameTemplate = output.zipNameTemplate
        state.entryNameTemplate = output.entryNameTemplate
        state.outputDir = output.outputDir
        state.continueOnFailure = output.continueOnFailure
        state.packPartial = output.packPartial
        state.groupByApp = output.groupByApp
        state.verifySignatures = output.verifySignatures
        state.includeMappings = output.includeMappings
        state.includeChecksums = output.includeChecksums
        state.compression = output.compression.name
        state.offline = output.offline
        state.extraGradleArgs = output.extraGradleArgs

        state.profiles = signing.profiles.map { it.toState() }.toMutableList()

        state.appSigning = signing.choiceByModule.map { (modulePath, choice) ->
            VariantHubSettings.AppSigningState().apply {
                this.modulePath = modulePath
                when (choice) {
                    is SigningChoice.Plugin -> {
                        mode = "PLUGIN"
                        profileId = choice.profileId
                    }
                    is SigningChoice.Project -> mode = "PROJECT"
                    is SigningChoice.Unsigned -> mode = "UNSIGNED"
                }
            }
        }.toMutableList()

        // 只保存仍然存在的变体，避免模块/flavor 变更后留下失效选择
        state.selections = discovery.apps.mapNotNull { app ->
            val selected = app.variants
                .filter { it.assembleTask in selectedTasks }
                .map { it.name }
            if (selected.isEmpty()) {
                null
            } else {
                VariantHubSettings.SelectionState().apply {
                    modulePath = app.modulePath
                    variants = selected.toMutableList()
                }
            }
        }.toMutableList()
    }

    /** 恢复上次选择：返回仍然有效的 assemble 任务集合。 */
    fun selectedTasksFrom(state: VariantHubSettings.Snapshot, discovery: DiscoveryResult): Set<String> {
        val byModule = discovery.apps.associateBy { it.modulePath }
        return state.selections.flatMap { entry ->
            val app = byModule[entry.modulePath] ?: return@flatMap emptyList()
            app.variants.filter { it.name in entry.variants }.map { it.assembleTask }
        }.toSet()
    }

    private fun VariantHubSettings.ProfileState.toModel(): SigningProfile = SigningProfile(
        id = id,
        name = name,
        storeFile = storeFile,
        storeType = storeType,
        keyAlias = keyAlias,
        v1 = v1,
        v2 = v2,
        rememberPassword = rememberPassword,
    )

    private fun SigningProfile.toState(): VariantHubSettings.ProfileState =
        VariantHubSettings.ProfileState().apply {
            id = this@toState.id
            name = this@toState.name
            storeFile = this@toState.storeFile
            storeType = this@toState.storeType
            keyAlias = this@toState.keyAlias
            v1 = this@toState.v1
            v2 = this@toState.v2
            rememberPassword = this@toState.rememberPassword
        }

    private fun VariantHubSettings.AppSigningState.toChoice(): SigningChoice = when (mode.uppercase()) {
        "PLUGIN" -> if (profileId.isNotBlank()) SigningChoice.Plugin(profileId) else SigningChoice.Project
        "UNSIGNED" -> SigningChoice.Unsigned
        else -> SigningChoice.Project
    }
}
