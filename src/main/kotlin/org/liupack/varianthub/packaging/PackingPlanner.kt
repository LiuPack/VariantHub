package org.liupack.varianthub.packaging

import org.liupack.varianthub.build.BuildResultKind

/**
 * 打包决策（纯逻辑，便于单测）。规则：
 * - 取消 → 不打包
 * - 没有成功产物 → 不打包
 * - 全部成功 → 正常命名
 * - 部分失败且允许 partial → 打包成功项，名字加 `-partial`
 * - 部分失败且不允许 partial（严格模式）→ 不打包
 *
 * @author LiuPack
 */
data class PackingDecision(
    val shouldPack: Boolean,
    val zipName: String,
    val skipReason: PackingSkipReason? = null,
)

enum class PackingSkipReason {
    CANCELLED,
    NO_ARTIFACTS,
    STRICT_MODE_FAILED,
}

object PackingPlanner {

    fun decide(
        result: BuildResultKind,
        cancelled: Boolean,
        artifactCount: Int,
        packPartial: Boolean,
        plannedZipName: String,
    ): PackingDecision {
        if (cancelled) return PackingDecision(false, plannedZipName, PackingSkipReason.CANCELLED)
        if (artifactCount <= 0) return PackingDecision(false, plannedZipName, PackingSkipReason.NO_ARTIFACTS)
        val successful = result == BuildResultKind.SUCCESS
        if (successful) return PackingDecision(true, plannedZipName)
        if (!packPartial) return PackingDecision(false, plannedZipName, PackingSkipReason.STRICT_MODE_FAILED)
        val partialName = plannedZipName.removeSuffix(".zip") + "-partial.zip"
        return PackingDecision(true, partialName)
    }
}
