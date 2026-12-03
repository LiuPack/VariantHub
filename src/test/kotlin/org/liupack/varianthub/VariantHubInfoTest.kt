package org.liupack.varianthub

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 保证 [VariantHubInfo.VERSION] 与 gradle.properties 的 version 不漂移。
 *
 * @author LiuPack
 */
class VariantHubInfoTest {

    @Test
    fun versionMatchesGradleProperties() {
        val properties = File("gradle.properties")
        assertTrue("缺少 gradle.properties", properties.isFile)
        val version = properties.readLines()
            .map { it.trim() }
            .firstOrNull { it.startsWith("version=") }
            ?.substringAfter("version=")
            ?.trim()
        assertEquals("gradle.properties 与 VariantHubInfo.VERSION 不一致", VariantHubInfo.VERSION, version)
    }
}
