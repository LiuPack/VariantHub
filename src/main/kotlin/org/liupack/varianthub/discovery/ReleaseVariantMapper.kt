package org.liupack.varianthub.discovery

import org.liupack.varianthub.model.ReleaseVariant

/**
 * 纯逻辑映射：模块快照 → release 变体列表。
 *
 * @author LiuPack
 */
object ReleaseVariantMapper {
    private const val RELEASE = "release"

    /** 只保留 buildType 为 release 的变体，按名称排序；缺少 buildFolder 时返回空列表。 */
    fun releaseVariants(raw: RawModule): List<ReleaseVariant> {
        val buildFolder = raw.buildFolder ?: return emptyList()
        return raw.variants
            .filter { isRelease(it) }
            .sortedBy { it.name.lowercase() }
            .map { toReleaseVariant(raw, it, buildFolder) }
    }

    /**
     * release 判定：buildType 为 release；buildType 缺失时退化为看变体名后缀，
     * 避免个别同步结果下 buildType 为空导致整个 app 被判成"无 release 变体"。
     */
    fun isRelease(variant: RawVariant): Boolean =
        variant.buildType.equals(RELEASE, ignoreCase = true) ||
            (variant.buildType.isBlank() && variant.name.lowercase().endsWith(RELEASE))

    private fun toReleaseVariant(raw: RawModule, variant: RawVariant, buildFolder: java.io.File): ReleaseVariant =
        ReleaseVariant(
            app = raw.moduleName,
            name = variant.name,
            buildType = variant.buildType.ifBlank { RELEASE },
            flavors = variant.productFlavors,
            displayName = variant.displayName,
            assembleTask = assembleTaskPath(raw.modulePath, variant),
            applicationId = variant.applicationId,
            versionName = variant.versionName,
            versionCode = variant.versionCode,
            signedByProject = variant.signedByProject,
            buildFolder = buildFolder,
            modulePath = raw.modulePath,
        )

    /**
     * 任务路径：优先模型给出的 assembleTaskName，为空时回退 assemble + 首字母大写。
     * 结果形如 ":appOne:assemblePaidRelease"（根工程模块则为 "assembleXxx"）。
     */
    fun assembleTaskPath(modulePath: String, variant: RawVariant): String {
        val task = variant.assembleTaskName?.takeIf { it.isNotBlank() } ?: fallbackTaskName(variant.name)
        val path = normalizeModulePath(modulePath)
        return if (path == ":" || path.isEmpty()) task else "$path:$task"
    }

    fun fallbackTaskName(variantName: String): String =
        "assemble" + variantName.replaceFirstChar { it.uppercaseChar() }

    /** 统一成 ":appOne" / ":feature:app" 形式。 */
    fun normalizeModulePath(modulePath: String): String {
        val trimmed = modulePath.trim().trimEnd(':')
        return when {
            trimmed.isEmpty() -> ":"
            trimmed.startsWith(":") -> trimmed
            else -> ":$trimmed"
        }
    }
}
