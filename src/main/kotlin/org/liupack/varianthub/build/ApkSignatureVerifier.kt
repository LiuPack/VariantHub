package org.liupack.varianthub.build

import java.io.File
import java.nio.file.Files
import java.nio.file.Path

/**
 * 可选的构建后签名复核：调用 Android SDK 的 `apksigner` 校验产物证书。
 *
 * 默认关闭；找不到 SDK / apksigner 时只提示跳过，不影响构建结果。
 */
data class SignatureCheckResult(
    val valid: Boolean,
    val certificateDn: String?,
    val detail: String,
)

object ApkSignatureVerifier {

    /** 从常见环境变量推测 Android SDK 根目录。 */
    fun resolveSdkRoot(env: Map<String, String> = System.getenv()): File? {
        val candidates = listOf("ANDROID_SDK_ROOT", "ANDROID_HOME", "ANDROID_SDK_HOME")
        return candidates.firstNotNullOfOrNull { key ->
            env[key]?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.isDirectory }
        }
    }

    /** 在 `<sdk>/build-tools/<version>/lib/apksigner.jar` 中挑一个（取版本号最大的目录）。 */
    fun findApksignerJar(sdkRoot: File?): Path? {
        val buildTools = sdkRoot?.resolve("build-tools") ?: return null
        if (!buildTools.isDirectory) return null
        val versions = buildTools.listFiles()?.filter { it.isDirectory } ?: return null
        return versions
            .sortedByDescending { versionKey(it.name) }
            .asSequence()
            .map { it.resolve("lib").resolve("apksigner.jar").toPath() }
            .firstOrNull { Files.isRegularFile(it) }
    }

    fun javaExecutable(): Path {
        val name = if (System.getProperty("os.name").orEmpty().lowercase().contains("win")) "java.exe" else "java"
        return Path.of(System.getProperty("java.home"), "bin", name)
    }

    /** 执行 `apksigner verify --print-certs`（输出量很小，直接读取）。 */
    fun verify(javaExecutable: Path, apksignerJar: Path, apk: Path): SignatureCheckResult =
        runCatching {
            val process = ProcessBuilder(
                javaExecutable.toString(),
                "-jar",
                apksignerJar.toString(),
                "verify",
                "--print-certs",
                apk.toString(),
            ).redirectErrorStream(true).start()
            val output = process.inputStream.bufferedReader().use { it.readText() }
            val exit = process.waitFor()
            parse(output, exit)
        }.getOrElse { error ->
            SignatureCheckResult(false, null, error.message ?: error.javaClass.simpleName)
        }

    /** 纯解析：便于单测。 */
    fun parse(output: String, exitCode: Int): SignatureCheckResult {
        val dn = Regex("certificate DN: (.+)").find(output)?.groupValues?.get(1)?.trim()
        val verified = output.contains("Verified using", ignoreCase = true) ||
            output.contains("Signer: certificate DN", ignoreCase = true) ||
            dn != null
        return SignatureCheckResult(
            valid = exitCode == 0 && verified,
            certificateDn = dn,
            detail = output.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty(),
        )
    }

    private fun versionKey(name: String): Int {
        val digits = name.split('.', '-').firstOrNull()?.filter { it.isDigit() }.orEmpty()
        return digits.toIntOrNull() ?: 0
    }
}
