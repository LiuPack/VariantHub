package org.liupack.varianthub.signing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * @author LiuPack
 */
class InitScriptGeneratorTest {

    private fun injection(
        modulePath: String = ":appOne",
        storeFile: String = "D:/keys/sample_release.jks",
        keyAlias: String = "SAMPLE",
        storeType: String? = "JKS",
        overrideFlavors: Boolean = false,
    ) = SigningInjection(
        modulePath = modulePath,
        storeFile = storeFile,
        keyAlias = keyAlias,
        v1 = true,
        v2 = false,
        overrideFlavors = overrideFlavors,
        storeType = storeType,
    )

    @Test
    fun containsNoPasswordLiterals() {
        val script = InitScriptGenerator.generate(listOf(injection()), "2026-11-30 11:30")
        assertFalse(script.contains("storePassword = '"))
        assertFalse(script.contains("keyPassword = '"))
        assertTrue(script.contains("getProperty(cfg.secretKey + '.storePassword')"))
        assertTrue(script.contains("getProperty(cfg.secretKey + '.keyPassword')"))
        assertTrue(script.contains("vh.secretsFile"))
    }

    @Test
    fun writesOneEntryPerModule() {
        val script = InitScriptGenerator.generate(
            listOf(injection(":appOne"), injection(":appThree", storeFile = "D:/keys/pda.jks")),
        )
        assertTrue(script.contains("':appOne': ["))
        assertTrue(script.contains("':appThree': ["))
        assertTrue(script.contains("secretKey: 'appOne'"))
        assertTrue(script.contains("secretKey: 'appThree'"))
    }

    @Test
    fun escapingHandlesBackslashAndQuote() {
        val script = InitScriptGenerator.generate(
            listOf(injection(storeFile = "C:\\Users\\O'Brien\\keys\\a.jks", keyAlias = "O'Brien")),
        )
        assertTrue(script.contains("storeFile: 'C:\\\\Users\\\\O\\'Brien\\\\keys\\\\a.jks'"))
        assertTrue(script.contains("keyAlias: 'O\\'Brien'"))
    }

    @Test
    fun autoStoreTypeBecomesNull() {
        assertTrue(InitScriptGenerator.generate(listOf(injection(storeType = "AUTO"))).contains("storeType: null"))
        assertTrue(InitScriptGenerator.generate(listOf(injection(storeType = null))).contains("storeType: null"))
        assertTrue(InitScriptGenerator.generate(listOf(injection(storeType = "PKCS12"))).contains("storeType: 'PKCS12'"))
    }

    @Test
    fun emptyInjectionListStillProducesValidMap() {
        val script = InitScriptGenerator.generate(emptyList())
        assertTrue(script.contains("def _vhModules = [:]"))
        assertTrue(script.contains("allprojects { proj ->"))
    }

    @Test
    fun flagsAreEmittedAsBooleans() {
        val script = InitScriptGenerator.generate(listOf(injection(overrideFlavors = true)))
        assertTrue(script.contains("v1: true"))
        assertTrue(script.contains("v2: false"))
        assertTrue(script.contains("overrideFlavors: true"))
    }

    @Test
    fun secretKeyIsDerivedFromModulePath() {
        assertEquals("appOne", SecretKeys.secretKey(":appOne"))
        assertEquals("feature_app", SecretKeys.secretKey(":feature:app"))
        assertEquals("root", SecretKeys.secretKey(":"))
        assertEquals("appOne.storePassword", SecretKeys.storePasswordKey(":appOne"))
        assertEquals("appOne.keyPassword", SecretKeys.keyPasswordKey(":appOne"))
    }
}
