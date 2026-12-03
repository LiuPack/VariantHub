package org.liupack.varianthub.signing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

/**
 * @author LiuPack
 */
class SecretsFileWriterTest {

    @Test
    fun writesPropertiesAndDeletesOnClose() {
        val secrets = SecretsFileWriter.write(
            mapOf(
                "appOne.storePassword" to "store-secret",
                "appOne.keyPassword" to "key-secret",
            ),
        )
        val path = secrets.path
        try {
            assertTrue(Files.isRegularFile(path))
            val text = Files.readAllLines(path).joinToString("\n")
            assertTrue(text.contains("appOne.storePassword=store-secret"))
            assertTrue(text.contains("appOne.keyPassword=key-secret"))
        } finally {
            secrets.close()
        }
        assertFalse("文件应已删除", Files.exists(path))
        assertFalse("临时目录应已删除", Files.exists(path.parent))
    }

    @Test
    fun closeIsIdempotent() {
        val secrets = SecretsFileWriter.write(mapOf("a.storePassword" to "x"))
        secrets.close()
        secrets.close()
        assertFalse(Files.exists(secrets.path))
    }

    @Test
    fun emptyEntriesProduceEmptyFile() {
        val secrets = SecretsFileWriter.write(emptyMap())
        try {
            assertTrue(Files.isRegularFile(secrets.path))
            assertEquals(0, Files.readAllLines(secrets.path).count { it.contains("=") })
        } finally {
            secrets.close()
        }
    }
}
