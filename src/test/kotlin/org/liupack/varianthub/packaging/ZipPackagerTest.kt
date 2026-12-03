package org.liupack.varianthub.packaging

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.liupack.varianthub.build.BuildCancellation
import org.liupack.varianthub.model.ZipCompression
import java.nio.file.Files
import java.util.zip.ZipFile

/**
 * @author LiuPack
 */
class ZipPackagerTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val packager = ZipPackager()

    private fun source(name: String, content: String): ZipEntrySource =
        source(name, name, content)

    private fun source(fileName: String, entryName: String, content: String): ZipEntrySource {
        val file = tmp.newFile(fileName)
        file.writeText(content)
        return ZipEntrySource(entryName, file.toPath())
    }

    private fun entries(zip: java.nio.file.Path): Map<String, String> {
        ZipFile(zip.toFile()).use { archive ->
            return archive.entries().asSequence().associate { entry ->
                entry.name to archive.getInputStream(entry).bufferedReader().readText()
            }
        }
    }

    @Test
    fun packsFilesAsStoredEntries() {
        val target = tmp.newFolder("out").toPath().resolve("bundle.zip")
        val result = packager.pack(
            listOf(source("a.apk", "AAA"), source("b.apk", "BBB")),
            target,
        )
        assertTrue("打包失败: " + result, result is ZipPackResult.Packed)
        assertEquals(2, (result as ZipPackResult.Packed).entryCount)
        assertEquals(mapOf("a.apk" to "AAA", "b.apk" to "BBB"), entries(target))
        assertFalse(Files.exists(target.resolveSibling(".bundle.zip.tmp")))
    }

    @Test
    fun packsFilesAsDeflatedEntries() {
        val target = tmp.newFolder("out").toPath().resolve("deflated.zip")
        val result = packager.pack(
            listOf(source("a.apk", "AAA")),
            target,
            ZipPackOptions(compression = ZipCompression.DEFLATED),
        )
        assertTrue(result is ZipPackResult.Packed)
        assertEquals(mapOf("a.apk" to "AAA"), entries(target))
    }

    @Test
    fun rejectsDuplicateEntryNames() {
        val target = tmp.newFolder("out").toPath().resolve("dup.zip")
        val result = packager.pack(
            listOf(source("first.apk", "a.apk", "1"), source("second.apk", "a.apk", "2")),
            target,
        )
        assertEquals(ZipPackFailure.DUPLICATE_ENTRY, (result as ZipPackResult.Failed).failure)
        assertFalse(Files.exists(target))
    }

    @Test
    fun refusesToOverwriteWithoutPermission() {
        val dir = tmp.newFolder("out").toPath()
        val target = dir.resolve("existing.zip")
        Files.writeString(target, "old")
        val result = packager.pack(listOf(source("a.apk", "AAA")), target)
        assertEquals(ZipPackFailure.TARGET_EXISTS, (result as ZipPackResult.Failed).failure)
        assertEquals("old", Files.readString(target))
    }

    @Test
    fun overwritesWhenAllowed() {
        val dir = tmp.newFolder("out").toPath()
        val target = dir.resolve("existing.zip")
        Files.writeString(target, "old")
        val result = packager.pack(
            listOf(source("a.apk", "AAA")),
            target,
            ZipPackOptions(allowOverwrite = true),
        )
        assertTrue(result is ZipPackResult.Packed)
        assertEquals(mapOf("a.apk" to "AAA"), entries(target))
    }

    @Test
    fun cancelsAndCleansTemporaryFile() {
        val dir = tmp.newFolder("out").toPath()
        val target = dir.resolve("cancelled.zip")
        val cancellation = BuildCancellation().apply { cancel() }
        val result = packager.pack(
            listOf(source("a.apk", "AAA")),
            target,
            ZipPackOptions(cancellation = cancellation),
        )
        assertEquals(ZipPackFailure.CANCELLED, (result as ZipPackResult.Failed).failure)
        assertFalse(Files.exists(target))
        assertFalse(Files.exists(dir.resolve(".cancelled.zip.tmp")))
    }

    @Test
    fun reportsProgress() {
        val dir = tmp.newFolder("out").toPath()
        val target = dir.resolve("progress.zip")
        var copied = 0L
        var total = 0L
        packager.pack(
            listOf(source("a.apk", "AAAA"), source("b.apk", "BB")),
            target,
            ZipPackOptions(onProgress = { c, t -> copied = c; total = t }),
        )
        assertEquals(6L, copied)
        assertEquals(6L, total)
    }

    @Test
    fun failsOnMissingSource() {
        val dir = tmp.newFolder("out").toPath()
        val result = packager.pack(
            listOf(ZipEntrySource("ghost.apk", dir.resolve("ghost.apk"))),
            dir.resolve("x.zip"),
        )
        assertEquals(ZipPackFailure.MISSING_SOURCE, (result as ZipPackResult.Failed).failure)
    }
}
