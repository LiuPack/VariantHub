package org.liupack.varianthub.packaging

import org.liupack.varianthub.model.ApkArtifact
import org.liupack.varianthub.model.ReleaseVariant
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant

/**
 * zip 内的可选附加项：SHA256SUMS.txt、build-info.json、mapping 文件。
 *
 * **绝不包含口令、keystore 内容或 secrets 文件路径。**
 *
 * @author LiuPack
 */
object ZipExtras {

    fun sha256Sums(artifacts: List<ApkArtifact>, entryNameOf: (ApkArtifact) -> String): String =
        artifacts
            .map { artifact -> artifact.sha256 + "  " + entryNameOf(artifact) }
            .sorted()
            .joinToString(separator = "\n", postfix = "\n")

    fun buildInfo(
        artifacts: List<ApkArtifact>,
        entryNameOf: (ApkArtifact) -> String,
        zipName: String,
        pluginVersion: String,
        generatedAt: Instant,
        projectName: String,
    ): String = buildString {
        appendLine("{")
        appendLine("  \"schemaVersion\": 1,")
        appendLine("  \"generatedAt\": \"" + generatedAt.toString() + "\",")
        appendLine("  \"project\": " + jsonString(projectName) + ",")
        appendLine("  \"pluginVersion\": " + jsonString(pluginVersion) + ",")
        appendLine("  \"zipName\": " + jsonString(zipName) + ",")
        appendLine("  \"apkCount\": " + artifacts.size + ",")
        appendLine("  \"artifacts\": [")
        artifacts.forEachIndexed { index, artifact ->
            appendLine("    {")
            appendLine("      \"app\": " + jsonString(artifact.app) + ",")
            appendLine("      \"variant\": " + jsonString(artifact.variant) + ",")
            appendLine("      \"applicationId\": " + jsonString(artifact.applicationId) + ",")
            appendLine("      \"versionName\": " + jsonString(artifact.versionName) + ",")
            appendLine("      \"versionCode\": " + (artifact.versionCode?.toString() ?: "null") + ",")
            appendLine("      \"entryName\": " + jsonString(entryNameOf(artifact)) + ",")
            appendLine("      \"bytes\": " + artifact.bytes + ",")
            appendLine("      \"sha256\": " + jsonString(artifact.sha256) + ",")
            appendLine("      \"signed\": " + artifact.signed)
            append("    }")
            if (index < artifacts.lastIndex) append(",")
            appendLine()
        }
        appendLine("  ]")
        appendLine("}")
    }

    /**
     * 定位某个变体的 R8 mapping 文件：`<build>/outputs/mapping/<flavor>/release/mapping.txt`。
     * 找不到返回 null（例如未开启 minify）。
     */
    fun findMappingFile(variant: ReleaseVariant): Path? {
        val mappingRoot = variant.buildFolder.toPath().resolve("outputs").resolve("mapping")
        if (!Files.isDirectory(mappingRoot)) return null
        val flavors = variant.flavors.map { it.lowercase() }.filter { it.isNotEmpty() }
        val candidates = mutableListOf<Path>()
        runCatching {
            Files.walk(mappingRoot, MAX_DEPTH).use { stream ->
                stream.filter { Files.isRegularFile(it) && it.nameCount > 0 }
                    .filter { it.fileName.toString().equals("mapping.txt", ignoreCase = true) }
                    .forEach { candidates.add(it) }
            }
        }
        if (candidates.isEmpty()) return null
        if (flavors.isEmpty()) return candidates.first()
        return candidates.firstOrNull { candidate ->
            val segments = mappingRoot.relativize(candidate).map { it.toString().lowercase() }
            flavors.all { flavor -> segments.any { segment -> segment == flavor } }
        } ?: candidates.firstOrNull { candidate ->
            val path = candidate.toString().lowercase()
            flavors.any { path.contains("/" + it + "/") }
        } ?: candidates.first()
    }

    /** mapping 在 zip 内的条目名。 */
    fun mappingEntryName(artifact: ApkArtifact): String =
        "mappings/" + artifact.app + "-" + artifact.variant + "-mapping.txt"

    private fun jsonString(value: String): String {
        val escaped = value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\t", "\\t")
        return "\"" + escaped + "\""
    }

    private const val MAX_DEPTH = 5
}
