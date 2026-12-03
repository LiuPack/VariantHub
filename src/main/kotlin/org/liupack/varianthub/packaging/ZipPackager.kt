package org.liupack.varianthub.packaging

import org.liupack.varianthub.model.ZipCompression
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * 流式写 zip：先写 `.<name>.zip.tmp`，成功后原子替换目标文件。
 *
 * APK 已压缩，默认 STORED（CPU 更省）；STORED 需要预先算出 size / crc。
 *
 * @author LiuPack
 */
class ZipPackager {

    fun pack(entries: List<ZipEntrySource>, target: Path, options: ZipPackOptions = ZipPackOptions()): ZipPackResult {
        if (entries.isEmpty()) {
            return ZipPackResult.Failed(ZipPackFailure.MISSING_SOURCE, "no entries to pack")
        }
        val duplicates = entries.map { it.entryName.lowercase() }
            .groupingBy { it }
            .eachCount()
            .filterValues { it > 1 }
            .keys
        if (duplicates.isNotEmpty()) {
            return ZipPackResult.Failed(ZipPackFailure.DUPLICATE_ENTRY, duplicates.joinToString(", "))
        }
        if (Files.exists(target) && !options.allowOverwrite) {
            return ZipPackResult.Failed(ZipPackFailure.TARGET_EXISTS, target.toString())
        }
        val missing = entries.firstOrNull { !Files.isRegularFile(it.file) }
        if (missing != null) {
            return ZipPackResult.Failed(ZipPackFailure.MISSING_SOURCE, missing.file.toString())
        }

        target.parent?.let { Files.createDirectories(it) }
        val temporary = target.resolveSibling("." + target.fileName.toString() + ".tmp")
        return try {
            write(entries, temporary, options)
            moveIntoPlace(temporary, target, options.allowOverwrite)
            ZipPackResult.Packed(target, entries.size, Files.size(target))
        } catch (cancelled: PackCancelledException) {
            runCatching { Files.deleteIfExists(temporary) }
            ZipPackResult.Failed(ZipPackFailure.CANCELLED, target.toString())
        } catch (error: Exception) {
            runCatching { Files.deleteIfExists(temporary) }
            ZipPackResult.Failed(ZipPackFailure.IO_ERROR, error.message ?: error.javaClass.simpleName)
        }
    }

    private fun write(entries: List<ZipEntrySource>, temporary: Path, options: ZipPackOptions) {
        val totalBytes = entries.sumOf { Files.size(it.file) }
        var copiedBytes = 0L
        ZipOutputStream(Files.newOutputStream(temporary)).use { zip ->
            for (source in entries) {
                ensureNotCancelled(options)
                val entry = ZipEntry(source.entryName)
                if (options.compression == ZipCompression.STORED) {
                    val checksum = checksumOf(source.file)
                    entry.method = ZipEntry.STORED
                    entry.size = checksum.size
                    entry.compressedSize = checksum.size
                    entry.crc = checksum.crc
                } else {
                    entry.method = ZipEntry.DEFLATED
                }
                zip.putNextEntry(entry)
                Files.newInputStream(source.file).use { input ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (true) {
                        ensureNotCancelled(options)
                        val read = input.read(buffer)
                        if (read < 0) break
                        zip.write(buffer, 0, read)
                        copiedBytes += read
                        options.onProgress(copiedBytes, totalBytes)
                    }
                }
                zip.closeEntry()
            }
        }
    }

    private fun moveIntoPlace(temporary: Path, target: Path, overwrite: Boolean) {
        val replace = if (overwrite) arrayOf<StandardCopyOption>(StandardCopyOption.REPLACE_EXISTING) else emptyArray()
        try {
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, *replace)
        } catch (atomicFailure: Exception) {
            try {
                Files.move(temporary, target, *replace)
            } catch (fallbackFailure: Exception) {
                runCatching { Files.deleteIfExists(temporary) }
                throw fallbackFailure
            }
        }
    }

    private fun ensureNotCancelled(options: ZipPackOptions) {
        if (options.cancellation?.isCancelled == true) throw PackCancelledException()
    }

    private class Checksum(val size: Long, val crc: Long)

    private fun checksumOf(file: Path): Checksum {
        val crc = CRC32()
        var size = 0L
        Files.newInputStream(file).use { input ->
            val buffer = ByteArray(BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                crc.update(buffer, 0, read)
                size += read
            }
        }
        return Checksum(size, crc.value)
    }

    private class PackCancelledException : RuntimeException()

    private companion object {
        const val BUFFER_SIZE = 64 * 1024
    }
}
