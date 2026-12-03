package org.liupack.varianthub.build

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * @author LiuPack
 */
class JavaCompatibilityHintTest {

    @Test
    fun detectsUnsupportedClassFileVersion() {
        assertTrue(
            JavaCompatibilityHint.isJdkMismatch(
                "Unsupported class file major version 69",
            ),
        )
    }

    @Test
    fun detectsInvalidJavaHome() {
        assertTrue(JavaCompatibilityHint.isJdkMismatch("ERROR: JAVA_HOME is set to an invalid directory"))
    }

    @Test
    fun caseInsensitive() {
        assertTrue(JavaCompatibilityHint.isJdkMismatch("GRADLE REQUIRES JAVA 17 or later"))
    }

    @Test
    fun ignoresUnrelatedErrors() {
        assertFalse(JavaCompatibilityHint.isJdkMismatch("> Task :appOne:assembleOssRelease FAILED"))
        assertFalse(JavaCompatibilityHint.isJdkMismatch("Duplicate class com.example.Foo"))
    }
}
