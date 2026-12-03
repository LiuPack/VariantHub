/**
 * @author LiuPack
 */
package org.liupack.varianthub.discovery

/**
 * 选择变体来源。
 *
 * 实测（sample-android / AI-262 / AGP 8.1.4）：`GradleAndroidModel.getVariants()` 只返回 1 个
 * 变体（当前选中项），完整列表在 `IdeAndroidProject.coreVariants`（appOne=12、appThree=6）。
 * 因此以 coreVariants 为准，为空时才退回 IDE 变体列表。
 */
object VariantSourceSelector {
    fun <T> select(ideVariants: List<T>, coreVariants: List<T>): List<T> =
        if (coreVariants.isNotEmpty()) coreVariants else ideVariants
}
