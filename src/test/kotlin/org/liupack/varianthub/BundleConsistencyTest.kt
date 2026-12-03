package org.liupack.varianthub

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Properties

/**
 * 资源包一致性：基础文件必须是英文（无中日韩字符），且 `_zh_CN` 与基础文件键集合完全一致。
 *
 * @author LiuPack
 */
class BundleConsistencyTest {

    private fun load(resource: String): Properties {
        val stream = BundleConsistencyTest::class.java.classLoader.getResourceAsStream(resource)
        assertTrue("缺少资源: " + resource, stream != null)
        return Properties().apply {
            stream!!.use { load(java.io.InputStreamReader(it, java.nio.charset.StandardCharsets.UTF_8)) }
        }
    }

    private val base by lazy { load("messages/VariantHubBundle.properties") }
    private val chinese by lazy { load("messages/VariantHubBundle_zh_CN.properties") }

    @Test
    fun baseBundleExists() {
        assertFalse("基础 bundle 不应为空", base.isEmpty)
    }

    @Test
    fun baseBundleHasNoCjkCharacters() {
        val offenders = base.stringPropertyNames()
            .filter { key -> base.getProperty(key).orEmpty().any { it.isCjk() } }
        assertTrue("基础 bundle 应只含英文，以下键含中日韩字符: " + offenders, offenders.isEmpty())
    }

    @Test
    fun chineseBundleHasSameKeys() {
        val missingInChinese = base.stringPropertyNames() - chinese.stringPropertyNames()
        val extraInChinese = chinese.stringPropertyNames() - base.stringPropertyNames()
        assertTrue("_zh_CN 缺少键: " + missingInChinese, missingInChinese.isEmpty())
        assertTrue("_zh_CN 多出键: " + extraInChinese, extraInChinese.isEmpty())
    }

    @Test
    fun noEmptyValues() {
        val emptyBase = base.stringPropertyNames().filter { base.getProperty(it).isNullOrBlank() }
        val emptyZh = chinese.stringPropertyNames().filter { chinese.getProperty(it).isNullOrBlank() }
        assertTrue("基础 bundle 存在空值: " + emptyBase, emptyBase.isEmpty())
        assertTrue("中文 bundle 存在空值: " + emptyZh, emptyZh.isEmpty())
    }

    @Test
    fun placeholdersMatchBetweenLocales() {
        val mismatched = base.stringPropertyNames().filter { key ->
            placeholderSet(base.getProperty(key).orEmpty()) != placeholderSet(chinese.getProperty(key).orEmpty())
        }
        assertTrue("占位符不一致: " + mismatched, mismatched.isEmpty())
    }

    private fun placeholderSet(value: String): Set<String> =
        Regex("\\{\\d+}").findAll(value).map { it.value }.toSet()

    private fun Char.isCjk(): Boolean =
        this in '\u4e00'..'\u9fff' || this in '\u3040'..'\u30ff' || this in '\uac00'..'\ud7af'
}
