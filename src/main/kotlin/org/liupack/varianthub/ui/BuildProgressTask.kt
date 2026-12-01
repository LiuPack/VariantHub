package org.liupack.varianthub.ui

import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.Task
import com.intellij.openapi.project.Project
import org.liupack.varianthub.VariantHubBundle
import org.liupack.varianthub.build.ApkArtifactFactory
import org.liupack.varianthub.build.ApkSignatureVerifier
import org.liupack.varianthub.build.ApkLocateOutcome
import org.liupack.varianthub.build.ApkLocator
import org.liupack.varianthub.build.BuildCancellation
import org.liupack.varianthub.build.BuildLockRegistry
import org.liupack.varianthub.build.BuildOutputListener
import org.liupack.varianthub.build.BuildPlan
import org.liupack.varianthub.build.BuildResultKind
import org.liupack.varianthub.build.BuildRunResult
import org.liupack.varianthub.build.GradleBuildRunner
import org.liupack.varianthub.build.GradleCommandBuilder
import org.liupack.varianthub.build.GradleCommandRequest
import org.liupack.varianthub.build.GradleCommandResult
import org.liupack.varianthub.build.GradleOutputParser
import org.liupack.varianthub.build.JavaCompatibilityHint
import org.liupack.varianthub.build.StaleApkPolicy
import org.liupack.varianthub.model.ApkArtifact
import org.liupack.varianthub.model.BuildOutcome
import org.liupack.varianthub.model.ReleaseVariant
import org.liupack.varianthub.packaging.PackingPlanner
import org.liupack.varianthub.packaging.UniqueNameAllocator
import org.liupack.varianthub.packaging.ZipExtras
import org.liupack.varianthub.packaging.ZipEntrySource
import org.liupack.varianthub.packaging.ZipPackOptions
import org.liupack.varianthub.packaging.ZipPackResult
import org.liupack.varianthub.packaging.ZipPackager
import org.liupack.varianthub.signing.InitScriptGenerator
import org.liupack.varianthub.signing.SecretsFile
import org.liupack.varianthub.signing.SecretsFileWriter
import org.liupack.varianthub.util.Redactor
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * 后台执行：生成脚本/口令文件 → 启动 Gradle → 实时输出到 Run 工具窗 → 解析 → 定位 APK → 打包 → 清理。
 */
class BuildProgressTask(
    private val project: Project,
    private val plan: BuildPlan,
    private val selectedVariants: List<ReleaseVariant>,
    private val settings: BuildOutputSettings,
    private val gradleRoot: Path,
    private val onFinished: (BuildOutcome, Path?) -> Unit,
) : Task.Backgroundable(project, VariantHubBundle.message("build.title"), true) {

    override fun run(indicator: ProgressIndicator) {
        val startTime = Instant.now()
        val lock = BuildLockRegistry.lockForProject(project)
        if (!lock.tryAcquire()) {
            notifyError(VariantHubBundle.message("build.locked"))
            return
        }
        // IDE 关闭 / 项目释放时自动取消构建（进程被杀、临时文件清理）
        val cancellation = BuildCancellation()
        val cancelOnDispose = com.intellij.openapi.Disposable { cancellation.cancel() }
        // 直接注册；若项目已释放会抛异常，这里静默降级（避免使用已废弃的 Disposer.isDisposed）
        val disposeRegistered = runCatching {
            com.intellij.openapi.util.Disposer.register(project, cancelOnDispose)
            true
        }.getOrDefault(false)

        val outputDir = Path.of(settings.outputDir)
        val logFile = outputDir.resolve("logs").resolve("build-" + TIMESTAMP.format(LocalDateTime.now()) + ".log")
        val workDir = Files.createTempDirectory("varianthub")
        var secrets: SecretsFile? = null
        var console: VariantHubConsole? = null
        try {
            val initScript = workDir.resolve("variantHub-signing.gradle")
            Files.writeString(initScript, InitScriptGenerator.generate(plan.injections, startTime.toString()))
            secrets = if (plan.secrets.isEmpty()) null else SecretsFileWriter.write(plan.secrets)

            val commandResult = GradleCommandBuilder().build(
                GradleCommandRequest(
                    gradleRoot = gradleRoot,
                    tasks = plan.tasks,
                    initScript = initScript,
                    secretsFile = secrets?.path,
                    continueOnFailure = settings.continueOnFailure,
                    offline = settings.offline,
                    extraArguments = settings.extraGradleArgs,
                ),
            )
            if (commandResult is GradleCommandResult.Rejected) {
                notifyError(VariantHubBundle.message("build.commandRejected", commandResult.failure.name))
                return
            }
            val command = (commandResult as GradleCommandResult.Ready).command

            val sink = VariantHubConsole(project).also { console = it; it.open() }
            val redactor = Redactor().apply { plan.secrets.values.forEach { register(it) } }
            val parser = GradleOutputParser()

            sink.println("> " + command.describe())
            indicator.text = VariantHubBundle.message("build.running")

            val jdkMismatch = java.util.concurrent.atomic.AtomicBoolean(false)
            val runResult = GradleBuildRunner().run(
                command = command,
                logFile = logFile,
                redactor = redactor,
                cancellation = cancellation,
                listener = object : BuildOutputListener {
                    override fun onLine(line: String) {
                        if (JavaCompatibilityHint.isJdkMismatch(line)) jdkMismatch.set(true)
                        parser.consume(line)
                        sink.println(line)
                        indicator.text2 = line.trim().take(120)
                        if (indicator.isCanceled) cancellation.cancel()
                    }

                    override fun onFinished(exitCode: Int, cancelled: Boolean) {
                        sink.println(
                            if (cancelled) VariantHubBundle.message("build.cancelledLine")
                            else VariantHubBundle.message("build.exitLine", exitCode),
                        )
                    }
                },
            )
            val exitCode = (runResult as? BuildRunResult.Completed)?.exitCode ?: -1
            val cancelled = (runResult as? BuildRunResult.Completed)?.cancelled ?: false
            if (jdkMismatch.get()) {
                sink.error(VariantHubBundle.message("build.jdkMismatch"))
                notifyError(VariantHubBundle.message("build.jdkMismatch"))
            }

            val parse = parser.snapshot()
            val failedTasks = parse.taskStates
                .filterValues { it == org.liupack.varianthub.model.TaskState.FAILED }
                .keys

            val artifacts = mutableListOf<ApkArtifact>()
            val failures = mutableListOf<String>()
            if (!cancelled) {
                indicator.text = VariantHubBundle.message("build.locating")
                for (variant in selectedVariants) {
                    // 任务失败的变体不采用磁盘上的旧 APK，直接跳过
                    if (variant.assembleTask in failedTasks) {
                        failures += "${variant.name}: TASK_FAILED"
                        sink.error(VariantHubBundle.message("build.taskFailed", variant.name))
                        continue
                    }
                    val taskState = parse.taskStates[variant.assembleTask]
                    when (
                        val located = ApkLocator().locate(
                            variant = variant,
                            buildStartedAt = startTime,
                            allowUnsigned = variant.modulePath in plan.allowUnsignedModulePaths,
                        )
                    ) {
                        is ApkLocateOutcome.Found -> {
                            val acceptable = located.apks.filter { apk ->
                                StaleApkPolicy.isAcceptable(apk.stale, taskState)
                            }
                            if (acceptable.size < located.apks.size) {
                                failures += "${variant.name}: STALE_APK"
                                sink.error(VariantHubBundle.message("build.staleSkipped", variant.name))
                            }
                            acceptable.forEach { apk ->
                                artifacts += ApkArtifactFactory.create(variant, apk)
                                sink.println(VariantHubBundle.message("build.foundApk", apk.file.toString()))
                            }
                        }
                        is ApkLocateOutcome.Missing -> {
                            failures += "${variant.name}: ${located.failure}"
                            sink.error(VariantHubBundle.message("build.missingApk", variant.name, located.failure.name))
                        }
                    }
                }
            }

            if (settings.verifySignatures && !cancelled) {
                indicator.text = VariantHubBundle.message("build.verifying")
                verifySignatures(sink, artifacts, failures)
            }
            val zipPath = packIfNeeded(indicator, artifacts, parse.result, cancelled, outputDir, workDir, sink)
            val outcome = BuildOutcome(
                exitCode = exitCode,
                cancelled = cancelled,
                taskResults = parse.taskStates,
                apks = artifacts,
                failures = failures,
                logFile = logFile,
            )
            notifyResult(outcome, zipPath)
            ApplicationManager.getApplication().invokeLater { onFinished(outcome, zipPath) }
        } catch (error: Exception) {
            console?.error(error.message ?: error.javaClass.simpleName)
            notifyError(error.message ?: error.javaClass.simpleName)
        } finally {
            if (disposeRegistered) runCatching { com.intellij.openapi.util.Disposer.dispose(cancelOnDispose) }
            runCatching { secrets?.close() }
            runCatching { Files.deleteIfExists(workDir.resolve("variantHub-signing.gradle")) }
            runCatching { Files.deleteIfExists(workDir) }
            lock.release()
            indicator.text = ""
        }
    }

    private fun packIfNeeded(
        indicator: ProgressIndicator,
        artifacts: List<ApkArtifact>,
        result: BuildResultKind,
        cancelled: Boolean,
        outputDir: Path,
        workDir: Path,
        sink: VariantHubConsole,
    ): Path? {
        val decision = PackingPlanner.decide(
            result = result,
            cancelled = cancelled || indicator.isCanceled,
            artifactCount = artifacts.size,
            packPartial = settings.packPartial,
            plannedZipName = plan.zipName,
        )
        if (!decision.shouldPack) {
            sink.println(VariantHubBundle.message("build.skipPacking"))
            return null
        }
        indicator.text = VariantHubBundle.message("build.packing")
        val baseNames = selectedVariants.mapIndexed { index, variant ->
            variant.name to plan.entryNames.getOrElse(index) { variant.name + ".apk" }
        }.toMap()
        val allocator = UniqueNameAllocator()
        val entryNameByArtifact = LinkedHashMap<ApkArtifact, String>()
        val entries = artifacts.map { artifact ->
            val name = allocator.allocate(baseNames[artifact.variant] ?: (artifact.variant + ".apk"))
            entryNameByArtifact[artifact] = name
            ZipEntrySource(name, artifact.file)
        }.toMutableList()

        val zipName = decision.zipName

        // 可选附加项（默认关闭）
        if (settings.includeMappings) {
            artifacts.forEach { artifact ->
                val variant = selectedVariants.firstOrNull { it.name == artifact.variant } ?: return@forEach
                val mapping = ZipExtras.findMappingFile(variant)
                if (mapping != null) {
                    entries += ZipEntrySource(ZipExtras.mappingEntryName(artifact), mapping)
                    sink.println(VariantHubBundle.message("build.mappingAdded", variant.name))
                }
            }
        }
        if (settings.includeChecksums) {
            val sums = workDir.resolve("SHA256SUMS.txt")
            Files.writeString(
                sums,
                ZipExtras.sha256Sums(artifacts) { artifact -> entryNameByArtifact[artifact] ?: (artifact.variant + ".apk") },
            )
            entries += ZipEntrySource("SHA256SUMS.txt", sums)

            val info = workDir.resolve("build-info.json")
            Files.writeString(
                info,
                ZipExtras.buildInfo(
                    artifacts = artifacts,
                    entryNameOf = { artifact -> entryNameByArtifact[artifact] ?: (artifact.variant + ".apk") },
                    zipName = zipName,
                    pluginVersion = pluginVersion(),
                    generatedAt = java.time.Instant.now(),
                    projectName = project.name,
                ),
            )
            entries += ZipEntrySource("build-info.json", info)
        }
        val target = outputDir.resolve(zipName)
        return when (
            val packed = ZipPackager().pack(
                entries,
                target,
                ZipPackOptions(
                    compression = settings.compression,
                    allowOverwrite = true,
                    onProgress = { copied, total -> indicator.fraction = if (total > 0) copied.toDouble() / total else 0.0 },
                ),
            )
        ) {
            is ZipPackResult.Packed -> {
                sink.println(VariantHubBundle.message("build.packed", packed.zip.toString(), packed.entryCount))
                packed.zip
            }
            is ZipPackResult.Failed -> {
                sink.error(VariantHubBundle.message("build.packFailed", packed.failure.name, packed.detail))
                null
            }
        }
    }

    /** 可选：用 apksigner 复核产物签名；失败记入 failures，不让构建结果失真。 */
    private fun verifySignatures(
        sink: VariantHubConsole,
        artifacts: List<ApkArtifact>,
        failures: MutableList<String>,
    ) {
        if (artifacts.isEmpty()) return
        val projectBase = project.basePath?.let { java.io.File(it) }
        val ideSdk = org.liupack.varianthub.discovery.AndroidSdkLocator.sdkRoot(project)
        val sdkRoot = ApkSignatureVerifier.resolveSdkRoot(projectBase = projectBase, ideSdkPath = ideSdk)
        val jar = ApkSignatureVerifier.findApksignerJar(sdkRoot)
        if (jar == null) {
            sink.error(VariantHubBundle.message("build.verifySkipped"))
            sink.println(
                VariantHubBundle.message(
                    "build.verifySearched",
                    ApkSignatureVerifier.triedPaths(projectBase = projectBase, ideSdkPath = ideSdk).joinToString(", "),
                ),
            )
            return
        }
        val java = ApkSignatureVerifier.javaExecutable()
        for (artifact in artifacts) {
            val check = ApkSignatureVerifier.verify(java, jar, artifact.file)
            if (check.valid) {
                sink.println(
                    VariantHubBundle.message("build.verifyOk", artifact.variant, check.certificateDn ?: "?"),
                )
            } else {
                failures += "${artifact.variant}: SIGNATURE_INVALID"
                sink.error(VariantHubBundle.message("build.verifyFailed", artifact.variant, check.detail))
            }
        }
    }

    private fun pluginVersion(): String = org.liupack.varianthub.VariantHubInfo.VERSION

    private fun notifyResult(outcome: BuildOutcome, zipPath: Path?) {
        val type = when {
            outcome.cancelled -> NotificationType.WARNING
            outcome.exitCode == 0 && outcome.failures.isEmpty() -> NotificationType.INFORMATION
            else -> NotificationType.WARNING
        }
        val content = VariantHubBundle.message(
            "build.notifySummary",
            outcome.apks.size,
            outcome.exitCode,
            zipPath?.fileName?.toString() ?: VariantHubBundle.message("result.noZip"),
        )
        notify(content, type)
    }

    private fun notifyError(message: String) = notify(message, NotificationType.ERROR)

    private fun notify(content: String, type: NotificationType) {
        NotificationGroupManager.getInstance()
            .getNotificationGroup("VariantHub")
            .createNotification(VariantHubBundle.message("build.title"), content, type)
            .notify(project)
    }

    private companion object {
        val TIMESTAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
    }
}
