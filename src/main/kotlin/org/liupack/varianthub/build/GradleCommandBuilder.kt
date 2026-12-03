package org.liupack.varianthub.build

import java.nio.file.Files
import java.nio.file.Path

/**
 * 拼装 `gradlew` 命令行：固定 `--console=plain --no-configuration-cache`，
 * 可选 `--continue` / `--offline`，注入 init 脚本与 secrets 文件参数，去重排序任务名。
 *
 * 额外参数走白名单：拒绝任何看起来像口令的参数，避免口令进 argv。
 *
 * @author LiuPack
 */
class GradleCommandBuilder(private val isWindows: Boolean = defaultIsWindows()) {

    fun build(request: GradleCommandRequest): GradleCommandResult {
        if (!Files.isDirectory(request.gradleRoot)) {
            return GradleCommandResult.Rejected(
                GradleCommandFailure.ROOT_MISSING,
                request.gradleRoot.toString(),
            )
        }
        val wrapper = findWrapper(request.gradleRoot)
            ?: return GradleCommandResult.Rejected(
                GradleCommandFailure.WRAPPER_MISSING,
                request.gradleRoot.toString(),
            )

        val tasks = request.tasks.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
        if (tasks.isEmpty()) {
            return GradleCommandResult.Rejected(GradleCommandFailure.NO_TASKS, "")
        }

        val extra = parseExtraArguments(request.extraArguments)
        if (extra.rejection != null) return extra.rejection

        val arguments = buildList {
            add("--console=plain")
            add("--no-configuration-cache")
            if (request.continueOnFailure) add("--continue")
            if (request.offline) add("--offline")
            request.initScript?.let {
                add("-I")
                add(it.toString())
            }
            request.secretsFile?.let { add("-Pvh.secretsFile=" + it.toString()) }
            addAll(extra.arguments)
            addAll(tasks)
        }
        return GradleCommandResult.Ready(
            GradleCommand(
                workingDirectory = request.gradleRoot,
                executable = wrapper,
                arguments = arguments,
            ),
        )
    }

    private fun findWrapper(root: Path): Path? {
        val candidates = if (isWindows) listOf("gradlew.bat", "gradlew") else listOf("gradlew")
        return candidates.map { root.resolve(it) }.firstOrNull { Files.isRegularFile(it) }
    }

    private class ExtraArguments(
        val arguments: List<String>,
        val rejection: GradleCommandResult.Rejected?,
    )

    private fun parseExtraArguments(raw: String): ExtraArguments {
        val tokens = raw.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        for (token in tokens) {
            if (FORBIDDEN.containsMatchIn(token)) {
                return ExtraArguments(
                    emptyList(),
                    GradleCommandResult.Rejected(GradleCommandFailure.FORBIDDEN_ARGUMENT, token),
                )
            }
        }
        return ExtraArguments(tokens, null)
    }

    private companion object {
        /** 口令类参数一律拒绝：它们会进入进程 argv。 */
        val FORBIDDEN = Regex("(pass(word)?|pwd|secret)", RegexOption.IGNORE_CASE)

        fun defaultIsWindows(): Boolean =
            System.getProperty("os.name").orEmpty().lowercase().contains("win")
    }
}
