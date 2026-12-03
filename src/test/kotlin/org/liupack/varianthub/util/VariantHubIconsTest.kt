package org.liupack.varianthub.util

import org.junit.Assert.assertNotNull
import org.junit.Test
import java.util.Properties

/**
 * 图标资源必须打进插件包：缺失时菜单会显示成空图标。
 *
 * @author LiuPack
 */
class VariantHubIconsTest {

    private val loader: ClassLoader = javaClass.classLoader

    @Test
    fun pluginIconsAreOnClasspath() {
        assertNotNull(loader.getResource("META-INF/pluginIcon.svg"))
        assertNotNull(loader.getResource("META-INF/pluginIcon_dark.svg"))
    }

    @Test
    fun actionIconsAreOnClasspath() {
        assertNotNull(loader.getResource("icons/batchBuild.svg"))
        assertNotNull(loader.getResource("icons/batchBuild_dark.svg"))
    }

    @Test
    fun iconSvgFilesAreWellFormed() {
        listOf(
            "META-INF/pluginIcon.svg",
            "META-INF/pluginIcon_dark.svg",
            "icons/batchBuild.svg",
            "icons/batchBuild_dark.svg",
        ).forEach { path ->
            val text = loader.getResourceAsStream(path)!!.bufferedReader().use { it.readText() }
            assertNotNull(text)
            check(text.contains("<svg")) { path + " 缺少 <svg> 根元素" }
            check(text.contains("viewBox")) { path + " 缺少 viewBox" }
        }
    }
}
