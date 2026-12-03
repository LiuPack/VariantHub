package org.liupack.varianthub.util

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * @author LiuPack
 */
class Sha256Test {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun hashesKnownContent() {
        val file = tmp.newFile("abc.txt")
        file.writeText("abc")
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", Sha256.of(file.toPath()))
    }

    @Test
    fun hashesEmptyFile() {
        val file = tmp.newFile("empty.txt")
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", Sha256.of(file.toPath()))
    }

    @Test
    fun hashesLargeFileStreaming() {
        val file = tmp.newFile("large.bin")
        file.writeBytes(ByteArray(200_000) { (it % 251).toByte() })
        assertEquals(Sha256.of(file.toPath()), Sha256.of(file.toPath()))
    }
}
