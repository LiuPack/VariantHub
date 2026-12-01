package org.liupack.varianthub

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 资源包按 IDE UI 语言解析；参考语言（基础包/中文包）都能被正确加载。
 */
class VariantHubBundleLocaleTest {

    @Test
    fun resolvedLocaleIsAvailable() {
        // 测试环境可能没有 Application，此时回退到 JVM locale，但不应抛异常
        VariantHubBundle.resolvedLocale()
    }

    @Test
    fun messagesAreNotEmpty() {
        assertFalse(VariantHubBundle.message("dialog.title").isBlank())
        assertFalse(VariantHubBundle.message("ui.startBuild").isBlank())
        assertFalse(VariantHubBundle.message("table.variant.app").isBlank())
    }

    @Test
    fun formatsPlaceholders() {
        val text = VariantHubBundle.message("ui.selectedCount", 2, 15)
        assertTrue("应替换占位符，实际: " + text, text.contains("2") && text.contains("15"))
        assertFalse("不应残留占位符，实际: " + text, text.contains("{0}"))
    }

    @Test
    fun missingKeyFallsBackToKey() {
        assertTrue(VariantHubBundle.message("no.such.key") == "no.such.key")
    }
}
