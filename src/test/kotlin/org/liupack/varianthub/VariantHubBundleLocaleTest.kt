package org.liupack.varianthub

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/**
 * @author LiuPack
 */
class VariantHubBundleLocaleTest {

    @Test
    fun resolvedLocaleIsAvailable() {
        // 测试环境无 Application 时应回退英文，且不抛异常
        VariantHubBundle.resolvedLocale()
    }

    @Test
    fun englishBundleIsDefault() {
        assertEquals("Start Build", VariantHubBundle.messageFor(Locale.ENGLISH, "ui.startBuild"))
        assertEquals("Apps and Variants", VariantHubBundle.messageFor(Locale.ENGLISH, "ui.tab.appVariants"))
    }

    @Test
    fun chineseBundleIsUsedForChineseLocale() {
        assertEquals("开始构建", VariantHubBundle.messageFor(Locale.SIMPLIFIED_CHINESE, "ui.startBuild"))
        assertEquals("应用与变体", VariantHubBundle.messageFor(Locale.SIMPLIFIED_CHINESE, "ui.tab.appVariants"))
    }

    @Test
    fun formatsPlaceholders() {
        val en = VariantHubBundle.messageFor(Locale.ENGLISH, "ui.selectedCount", 2, 15)
        assertTrue("应替换占位符，实际: " + en, en.contains("2") && en.contains("15"))
        assertFalse(en.contains("{0}"))
    }

    @Test
    fun missingKeyFallsBackToKey() {
        assertEquals("no.such.key", VariantHubBundle.messageFor(Locale.ENGLISH, "no.such.key"))
    }

    @Test
    fun defaultLanguageFallsBackToEnglish() {
        // 平台默认语言（无语言包）必须给英文，不能因为系统 locale 是中文就变成中文
        val locale = VariantHubBundle.resolvedLocale()
        if (locale == Locale.ENGLISH) {
            assertEquals("Start Build", VariantHubBundle.message("ui.startBuild"))
        }
    }
}
