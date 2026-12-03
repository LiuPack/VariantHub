package org.liupack.varianthub

import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * 冒烟测试：验证资源包在测试运行时可用（T0 测试骨架）。
 *
 * @author LiuPack
 */
class VariantHubBundleTest {
    @Test
    fun bundleProvidesTitles() {
        assertFalse(VariantHubBundle.message("dialog.title").isBlank())
        assertFalse(VariantHubBundle.message("action.batchBuildRelease.text").isBlank())
    }
}
