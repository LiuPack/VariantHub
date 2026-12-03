package org.liupack.varianthub.build

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.liupack.varianthub.signing.InitScriptGenerator
import org.liupack.varianthub.signing.SecretsFileWriter
import org.liupack.varianthub.signing.SigningInjection
import org.liupack.varianthub.signing.SigningProfileValidator
import org.liupack.varianthub.signing.SigningValidationInput
import org.liupack.varianthub.signing.SigningCheck
import org.liupack.varianthub.util.Redactor
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import java.time.Instant

/**
 * 可选 E2E：对真实业务工程执行一次"注入签名 + 构建"。
 *
 * 默认跳过；设置环境变量后运行：
 * ```
 * VARIANTHUB_E2E_PROJECT=D:/samples/sample-android
 * VARIANTHUB_E2E_TASK=:appOne:assembleOssRelease
 * VARIANTHUB_E2E_KEYSTORE=<绝对路径>.jks
 * VARIANTHUB_E2E_STORE_PASS=...  VARIANTHUB_E2E_KEY_PASS=...  VARIANTHUB_E2E_ALIAS=...
 * VARIANTHUB_E2E_JAVA_HOME=D:/Android/Jdk      # 业务工程用的 Gradle JDK（AGP 8.1 需 JDK 17）
 * ```
 *
 * @author LiuPack
 */
class GradleE2ESmokeTest {

    /** 先读 -PvhE2e* 转发的系统属性，再退回环境变量（环境变量在 daemon 下不可靠）。 */
    private fun param(property: String, envName: String): String? =
        System.getProperty("varianthub.$property")?.takeIf { it.isNotBlank() }
            ?: System.getenv(envName)?.takeIf { it.isNotBlank() }

    /**
     * 可选 E2E（第二阶段）：对已构建出的真实 APK 走"定位 → 哈希 → 命名 → 打包"链路。
     * 需要 `-PvhE2eProject`，以及 `-PvhE2eModule` / `-PvhE2eFlavor` / `-PvhE2eVariantName`。
     */
    @Test
    fun locatesAndPacksBuiltApk() {
        val projectRoot = param("vhE2eProject", "VARIANTHUB_E2E_PROJECT")
        assumeTrue("未设置 VARIANTHUB_E2E_PROJECT，跳过 E2E", projectRoot != null)
        val root = Path.of(projectRoot!!)
        val module = param("vhE2eModule", "VARIANTHUB_E2E_MODULE") ?: "appTwo"
        val flavor = param("vhE2eFlavor", "VARIANTHUB_E2E_FLAVOR") ?: "free"
        val variantName = param("vhE2eVariantName", "VARIANTHUB_E2E_VARIANT") ?: "freeRelease"
        val versionName = param("vhE2eVersionName", "VARIANTHUB_E2E_VERSION") ?: "1.2.3"

        val variant = org.liupack.varianthub.model.ReleaseVariant(
            app = module,
            name = variantName,
            buildType = "release",
            flavors = listOf(flavor),
            displayName = variantName,
            assembleTask = ":$module:assemble$variantName",
            applicationId = "com.example.app",
            versionName = versionName,
            versionCode = null,
            signedByProject = true,
            buildFolder = root.resolve(module).resolve("build").toFile(),
        )

        val located = ApkLocator().locate(variant)
        assertTrue("未定位到 APK（先跑一次构建）: " + located, located is ApkLocateOutcome.Found)
        val apks = (located as ApkLocateOutcome.Found).apks
        assertEquals(ApkSource.METADATA, apks.single().source)

        val artifact = ApkArtifactFactory.create(variant, apks.single())
        assertEquals(64, artifact.sha256.length)
        assertTrue("APK 大小异常: " + artifact.bytes, artifact.bytes > 1_000_000)
        assertTrue("应为已签名产物", artifact.signed)

        val entryName = (org.liupack.varianthub.packaging.NameTemplate.renderEntry(
            "{app}-{variant}-{versionName}.apk",
            mapOf("app" to module, "variant" to variantName, "versionName" to versionName),
        ) as org.liupack.varianthub.packaging.TemplateResult.Rendered).text
        assertEquals("appTwo-freeRelease-1.2.3.apk", entryName)

        val zip = Path.of("build", "e2e", "e2e-bundle.zip")
        Files.createDirectories(zip.parent)
        val packed = org.liupack.varianthub.packaging.ZipPackager().pack(
            listOf(org.liupack.varianthub.packaging.ZipEntrySource(entryName, artifact.file)),
            zip,
            org.liupack.varianthub.packaging.ZipPackOptions(allowOverwrite = true),
        )
        assertTrue("打包失败: " + packed, packed is org.liupack.varianthub.packaging.ZipPackResult.Packed)
        java.util.zip.ZipFile(zip.toFile()).use { archive ->
            val names = archive.entries().asSequence().map { it.name }.toList()
            assertEquals(listOf(entryName), names)
        }
        println("E2E 打包产物: $zip (${artifact.bytes} bytes, sha256=${artifact.sha256.take(16)}...)")
    }

    @Test
    fun injectsSignatureAndBuildsApk() {
        val projectRoot = param("vhE2eProject", "VARIANTHUB_E2E_PROJECT")
        assumeTrue("未设置 VARIANTHUB_E2E_PROJECT，跳过 E2E", projectRoot != null)
        val root = Path.of(projectRoot!!)
        assumeTrue("业务工程不存在: " + root, Files.isDirectory(root))

        val task = param("vhE2eTask", "VARIANTHUB_E2E_TASK") ?: ":appOne:assembleOssRelease"
        val keystore = param("vhE2eKeystore", "VARIANTHUB_E2E_KEYSTORE") ?: File("src/test/resources/keystore/vh-test.jks").absolutePath
        val storePass = param("vhE2eStorePass", "VARIANTHUB_E2E_STORE_PASS") ?: "vh-test-pass"
        val keyPass = param("vhE2eKeyPass", "VARIANTHUB_E2E_KEY_PASS") ?: storePass
        val alias = param("vhE2eAlias", "VARIANTHUB_E2E_ALIAS") ?: "vh-test"

        // 1) 先校验 keystore
        val check = SigningProfileValidator.validate(
            SigningValidationInput(keystore, "AUTO", alias, storePass, keyPass),
        )
        assertTrue("keystore 校验失败: " + check, check is SigningCheck.Valid)

        val modulePath = task.substringBeforeLast(':').ifEmpty { ":" }
        val workDir = Files.createTempDirectory("varianthub-e2e")
        try {
            // 2) 生成 init 脚本 + secrets 文件
            val initScript = workDir.resolve("variantHub-signing.gradle")
            Files.writeString(
                initScript,
                InitScriptGenerator.generate(
                    listOf(
                        SigningInjection(
                            modulePath = modulePath,
                            storeFile = Path.of(keystore).toAbsolutePath().toString().replace('\\', '/'),
                            keyAlias = alias,
                            v1 = true,
                            v2 = true,
                            overrideFlavors = true,
                            storeType = "JKS",
                        ),
                    ),
                    Instant.now().toString(),
                ),
            )
            SecretsFileWriter.write(
                mapOf(
                    org.liupack.varianthub.signing.SecretKeys.storePasswordKey(modulePath) to storePass,
                    org.liupack.varianthub.signing.SecretKeys.keyPasswordKey(modulePath) to keyPass,
                ),
            ).use { secrets ->
                // 3) 拼装并执行构建
                val builder = GradleCommandBuilder()
                val built = builder.build(
                    GradleCommandRequest(
                        gradleRoot = root,
                        tasks = listOf(task),
                        initScript = initScript,
                        secretsFile = secrets.path,
                        continueOnFailure = false,
                    ),
                )
                assertTrue("命令拼装失败: " + built, built is GradleCommandResult.Ready)
                val command = (built as GradleCommandResult.Ready).command.copy(
                    environment = param("vhE2eJavaHome", "VARIANTHUB_E2E_JAVA_HOME")?.let { mapOf("JAVA_HOME" to it) }
                        ?: emptyMap(),
                )

                // 日志落到 build/e2e，失败后仍可复看
                val logDir = Path.of("build", "e2e")
                Files.createDirectories(logDir)
                val logFile = logDir.resolve("build-e2e-" + System.currentTimeMillis() + ".log")
                val redactor = Redactor().apply { register(storePass); register(keyPass) }
                val started = Instant.now()
                val result = GradleBuildRunner().run(
                    command = command,
                    logFile = logFile,
                    redactor = redactor,
                    cancellation = BuildCancellation(),
                    listener = object : BuildOutputListener {},
                )
                val elapsed = Duration.between(started, Instant.now()).toSeconds()
                println("E2E 构建耗时 ${elapsed}s，日志: $logFile")

                assertTrue("构建未能启动: " + result, result is BuildRunResult.Completed)
                val completed = result as BuildRunResult.Completed
                if (completed.exitCode != 0) {
                    println(Files.readAllLines(logFile).takeLast(80).joinToString("\n"))
                }
                assertEquals("构建失败，见日志: " + logFile, 0, completed.exitCode)
                assertFalse(completed.cancelled)
            }
        } finally {
            // init 脚本不含口令，保留以便复看；secrets 文件由 SecretsFile.close() 删除
            runCatching { Files.deleteIfExists(workDir.resolve("variantHub-signing.gradle")) }
            runCatching { Files.deleteIfExists(workDir) }
        }
    }
}
