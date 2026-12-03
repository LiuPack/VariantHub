package org.liupack.varianthub.ui

import org.liupack.varianthub.model.AppTarget
import org.liupack.varianthub.model.ReleaseVariant

/**
 * 应用与变体表的一行。
 *
 * @author LiuPack
 */
data class VariantRow(
    val app: AppTarget,
    val variant: ReleaseVariant,
) {
    val key: String get() = variant.assembleTask
}
