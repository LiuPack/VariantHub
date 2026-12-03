package org.liupack.varianthub.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * @author LiuPack
 */
class RedactorTest {

    @Test
    fun replacesRegisteredSecret() {
        val redactor = Redactor().apply { register("secret-pass") }
        assertEquals("line: ****** ok", redactor.redact("line: secret-pass ok"))
    }

    @Test
    fun ignoresBlankAndTooShortSecrets() {
        val redactor = Redactor().apply {
            register("")
            register("  ")
            register("ab")
            register(null)
        }
        assertTrue(redactor.isEmpty())
        assertEquals("ab cd", redactor.redact("ab cd"))
    }

    @Test
    fun replacesLongerSecretFirst() {
        val redactor = Redactor().apply {
            register("abc")
            register("abcdef")
        }
        assertEquals("******", redactor.redact("abcdef"))
    }

    @Test
    fun replacesEveryOccurrence() {
        val redactor = Redactor().apply { register("p@ss") }
        assertEquals("******-******", redactor.redact("p@ss-p@ss"))
    }

    @Test
    fun leavesPlainTextUntouched() {
        val redactor = Redactor().apply { register("nothing-here") }
        assertEquals("hello world", redactor.redact("hello world"))
        assertFalse(redactor.isEmpty())
    }
}
