package org.liupack.varianthub.packaging

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * @author LiuPack
 */
class NameSanitizerTest {

    @Test
    fun stripsIllegalCharacters() {
        assertEquals("abcdefghij.apk", NameSanitizer.sanitize("a<b>c:d\"e/f\\g|h?i*j.apk"))
    }

    @Test
    fun trimsTrailingDotsAndSpaces() {
        assertEquals("release.apk", NameSanitizer.sanitize("release.apk...  "))
    }

    @Test
    fun prefixesWindowsReservedNames() {
        assertEquals("_CON.apk", NameSanitizer.sanitize("CON.apk"))
        assertEquals("_NUL", NameSanitizer.sanitize("NUL"))
    }

    @Test
    fun truncatesLongNamesKeepingExtension() {
        val long = "a".repeat(200) + ".apk"
        val result = NameSanitizer.sanitize(long, maxLength = 20)
        assertEquals(20, result.length)
        assertTrue(result.endsWith(".apk"))
    }

    @Test
    fun fallsBackWhenNameBecomesEmpty() {
        assertEquals("output", NameSanitizer.sanitize("///???"))
    }

    @Test
    fun keepsDirectorySeparatorsInEntryPath() {
        assertEquals("appOne/ossRelease.apk", NameSanitizer.sanitizeEntryPath("appOne/ossRelease.apk"))
    }

    @Test
    fun sanitizesEachPathSegment() {
        assertEquals("appOne/ab.apk", NameSanitizer.sanitizeEntryPath("app:One/a?b.apk"))
    }

    @Test
    fun dropsDotSegments() {
        assertEquals("appOne/x.apk", NameSanitizer.sanitizeEntryPath("appOne/../x.apk"))
    }

    @Test
    fun keepsChineseNames() {
        val result = NameSanitizer.sanitize("中文包名-v1.0.apk")
        assertEquals("中文包名-v1.0.apk", result)
        assertFalse(result.contains("/"))
    }
}
