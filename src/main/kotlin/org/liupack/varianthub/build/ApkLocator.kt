package org.liupack.varianthub.build

import com.google.gson.JsonParser
import org.liupack.varianthub.model.ReleaseVariant
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import java.time.Instant
import kotlin.io.path.extension
import kotlin.io.path.name
import kotlin.io.path.nameWithoutExtension

/**
 * 以 AGP 的 output-metadata.json 为准定位真实 APK（兼容自定义文件名与 split APK），
 * 找不到时回退扫描 outputs/apk 目录树（按 flavor 目录名匹配）。
 *
 * 不假设 APK 文件名：业务工程会用 `applicationVariants` 改 outputFileName。
 *
 * @author LiuPack
 */
class ApkLocator {

    fun locate(
        variant: ReleaseVariant,
        buildStartedAt: Instant? = null,
        allowUnsigned: Boolean = false,
    ): ApkLocateOutcome {
        val outputs = variant.buildFolder.toPath().resolve("outputs").resolve("apk")
        if (!Files.isDirectory(outputs)) {
            return ApkLocateOutcome.Missing(ApkLocateFailure.NO_OUTPUT_DIR, outputs.toString())
        }

        val fromMetadata = findViaMetadata(outputs, variant.name)
        val source = if (fromMetadata.isNotEmpty()) ApkSource.METADATA else ApkSource.SCAN
        val candidates = if (fromMetadata.isNotEmpty()) fromMetadata else findViaScan(outputs, variant)
        if (candidates.isEmpty()) {
            return ApkLocateOutcome.Missing(ApkLocateFailure.NO_APK_FOUND, outputs.toString())
        }

        val usable = candidates.filter { allowUnsigned || !isUnsigned(it) }
        if (usable.isEmpty()) {
            return ApkLocateOutcome.Missing(
                ApkLocateFailure.ONLY_UNSIGNED,
                candidates.joinToString(", ") { it.name },
            )
        }
        return ApkLocateOutcome.Found(
            usable.distinct().map { path ->
                LocatedApk(
                    variantName = variant.name,
                    file = path,
                    source = source,
                    stale = isStale(path, buildStartedAt),
                )
            },
        )
    }

    private fun findViaMetadata(outputs: Path, variantName: String): List<Path> {
        val result = mutableListOf<Path>()
        walk(outputs) { candidate ->
            if (candidate.name != METADATA_FILE) return@walk
            val json = runCatching { Files.readString(candidate) }.getOrNull() ?: return@walk
            val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return@walk
            val metadataVariant = root.get("variantName")?.asString ?: return@walk
            if (!metadataVariant.equals(variantName, ignoreCase = true)) return@walk
            val elements = root.getAsJsonArray("elements") ?: return@walk
            val directory = candidate.parent ?: return@walk
            for (element in elements) {
                val outputFile = element.asJsonObject.get("outputFile")?.asString
                if (outputFile.isNullOrBlank()) continue
                val apk = directory.resolve(outputFile)
                if (Files.isRegularFile(apk)) result.add(apk)
            }
        }
        return result
    }

    private fun findViaScan(outputs: Path, variant: ReleaseVariant): List<Path> {
        // 允许的目录段：变体名 / displayName / 各 flavor / flavor 拼接 / buildType —— 必须**完全相等**。
        // 注意不能用子串匹配：短名字可能是别的名字的一部分，会把别的 flavor 的 APK 认成本变体的。
        val accepted = LinkedHashSet<String>()
        // 注意不要把 buildType（release）放进来：它是所有产物都有的公共段，会把任意 release 目录都命中。
        accepted.add(variant.name.lowercase())
        accepted.add(variant.displayName.lowercase())
        variant.flavors.forEach { flavor ->
            accepted.add(flavor.lowercase())
        }
        if (variant.flavors.isNotEmpty()) {
            accepted.add(variant.flavors.joinToString("").lowercase())
            accepted.add(variant.flavors.joinToString("-").lowercase())
        }

        val result = mutableListOf<Path>()
        walk(outputs) { candidate ->
            if (candidate.extension.lowercase() != "apk") return@walk
            val segments = outputs.relativize(candidate)
                .map { it.toString().lowercase() }
            val directorySegments = segments.dropLast(1)
            if (directorySegments.any { it in accepted }) result.add(candidate)
        }
        return result
    }

    private fun walk(root: Path, action: (Path) -> Unit) {
        runCatching {
            Files.walk(root, MAX_DEPTH).use { stream ->
                stream.filter { Files.isRegularFile(it) }.forEach { action(it) }
            }
        }
    }

    private fun isUnsigned(path: Path): Boolean = path.nameWithoutExtension.endsWith("-unsigned", ignoreCase = true)

    private fun isStale(path: Path, buildStartedAt: Instant?): Boolean {
        if (buildStartedAt == null) return false
        val modified = runCatching { Files.getLastModifiedTime(path).toInstant() }.getOrNull() ?: return false
        return modified.isBefore(buildStartedAt.minus(STALE_MARGIN))
    }

    private companion object {
        const val METADATA_FILE = "output-metadata.json"
        const val MAX_DEPTH = 6
        val STALE_MARGIN: Duration = Duration.ofMinutes(2)
    }
}
