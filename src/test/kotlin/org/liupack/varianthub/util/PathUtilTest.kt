package org.liupack.varianthub.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * @author LiuPack
 */
class PathUtilTest {

    @Test
    fun resolvesRelativePathAgainstBaseDir() {
        val base = File("D:/project")
        val resolved = PathUtil.resolve(base, "keys/release.jks")
        assertTrue(resolved.path.replace('\\', '/').endsWith("keys/release.jks"))
    }

    @Test
    fun keepsAbsolutePath() {
        val absolute = File("D:/keys/release.jks")
        assertEquals(absolute.path, PathUtil.resolve(File("D:/other"), "D:/keys/release.jks").path)
    }

    @Test
    fun handlesNullBaseDir() {
        assertEquals(File("keys/release.jks").path, PathUtil.resolve(null, "keys/release.jks").path)
    }

    @Test
    fun usesForwardSlashes() {
        val unix = PathUtil.toUnixSeparators(File("D:/a/b.jks"))
        assertTrue(unix.contains("/"))
        assertTrue(!unix.contains("\\"))
    }
}
