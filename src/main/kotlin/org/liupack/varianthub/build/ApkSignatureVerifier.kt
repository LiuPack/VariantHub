package org.liupack.varianthub.build

import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties

/**
 * 可选的构建后签名复核：调用 Android SDK 的 `apksigner` 校验产物证书。
 *
 * 默认关闭；找不到 SDK / apksigner 时只提示跳过，不影响构建结果。
 *
 * @author LiuPack
 */
data class SignatureCheckResult(
    val valid: Boolean,
    val certificateDn: String?,
    val detail: String,
)

object ApkSignatureVerifier {

    /**
     * 按优先级列出候选 SDK 根目录，并过滤出"看起来像 SDK"的目录。
     *
     * 顺序：IDE 设置 → 工程的 local.properties(`sdk.dir`) → 环境变量。
     */
    fun resolveSdkRoot(
        env: Map<String, String> = System.getenv(),
        projectBase: File? = null,
        ideSdkPath: File? = null,
    ): File? = candidates(env, projectBase, ideSdkPath).firstOrNull { looksLikeSdk(it) }

    fun triedPaths(
        env: Map<String, String> = System.getenv(),
        projectBase: File? = null,
        ideSdkPath: File? = null,
    ): List<String> = candidates(env, projectBase, ideSdkPath).map { it.absolutePath }

    private fun candidates(env: Map<String, String>, projectBase: File?, ideSdkPath: File?): List<File> {
        val result = LinkedHashSet<File>()
        ideSdkPath?.let { result.add(it) }
        projectBase?.let { base -> localPropertiesSdkDir(base)?.let { result.add(it) } }
        env["ANDROID_HOME"]?.takeIf { it.isNotBlank() }?.let { result.add(File(it)) }
        env["ANDROID_SDK_ROOT"]?.takeIf { it.isNotBlank() }?.let { result.add(File(it)) }
        // ANDROID_SDK_HOME 在 Windows 上常指向"SDK 的父目录"（AVD home），顺带试 <home>/Sdk
        env["ANDROID_SDK_HOME"]?.takeIf { it.isNotBlank() }?.let { home ->
            result.add(File(home))
            result.add(File(home, "Sdk"))
        }
        return result.toList()
    }

    /** 读取工程根目录 `local.properties` 的 `sdk.dir`（缺失或不可读返回 null）。 */
    fun localPropertiesSdkDir(projectBase: File): File? {
        val file = File(projectBase, "local.properties")
        if (!file.isFile) return null
        return runCatching {
            val properties = Properties()
            file.inputStream().use { properties.load(it) }
            val raw = properties.getProperty("sdk.dir")?.trim()
            if (raw.isNullOrEmpty()) null else File(raw)
        }.getOrNull()
    }

    private fun looksLikeSdk(dir: File): Boolean {
        if (!dir.isDirectory) return false
        return File(dir, "build-tools").isDirectory || File(dir, "platform-tools").isDirectory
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
