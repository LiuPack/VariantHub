package org.liupack.varianthub

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Properties

/**
 * plugin.xml 的 i18n 守卫：
 * 1. 描述符里不允许出现中文等 CJK 字符（可本地化文案必须走 resource bundle）；
 * 2. 若出现 `%key` 形式的 bundle 引用，key 必须在基础 bundle 中存在。
 *
 * @author LiuPack
 */
class PluginXmlI18nTest {

    private val pluginXml = File("src/main/resources/META-INF/plugin.xml")
    private val baseBundle: Properties by lazy {
        val stream = PluginXmlI18nTest::class.java.classLoader
            .getResourceAsStream("messages/VariantHubBundle.properties")
        assertTrue("缺少基础 bundle", stream != null)
        Properties().apply { stream!!.use { load(it) } }
    }

    @Test
    fun pluginXmlExists() {
        assertTrue("缺少 plugin.xml", pluginXml.isFile)
    }

    @Test
    fun pluginXmlHasNoCjkCharacters() {
        val text = pluginXml.readText()
        val offenders = text.lineSequence().withIndex()
            .filter { (_, line) -> line.any { it.isCjk() } }
            .map { (index, line) -> (index + 1).toString() + ": " + line.trim().take(60) }
            .toList()
        assertTrue("plugin.xml 不应包含 CJK 文案（应走 bundle），问题行: " + offenders, offenders.isEmpty())
    }

    @Test
    fun everyPercentReferenceExistsInBundle() {
        val references = Regex("%([A-Za-z0-9_.-]+)").findAll(pluginXml.readText())
            .map { it.groupValues[1] }
            .toSet()
        val missing = references.filter { !baseBundle.containsKey(it) }
        assertTrue("plugin.xml 引用了 bundle 中不存在的 key: " + missing, missing.isEmpty())
    }

    @Test
    fun baseBundleLoadable() {
        assertFalse("基础 bundle 为空", baseBundle.isEmpty)
    }

    private fun Char.isCjk(): Boolean =
        this in '\u4e00'..'\u9fff' || this in '\u3040'..'\u30ff' || this in '\uac00'..'\ud7af'
}
