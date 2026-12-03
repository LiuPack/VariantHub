package org.liupack.varianthub.ui

import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.Messages
import com.intellij.ui.JBColor
import com.intellij.ui.components.JBLabel
import org.liupack.varianthub.VariantHubBundle
import org.liupack.varianthub.discovery.AndroidTargetDiscovery
import org.liupack.varianthub.discovery.DiscoveryResult
import org.liupack.varianthub.discovery.Issue
import org.liupack.varianthub.discovery.IssueSeverity
import org.liupack.varianthub.build.BuildPlanFactory
import org.liupack.varianthub.build.BuildPlanOutcome
import org.liupack.varianthub.settings.SettingsMapper
import org.liupack.varianthub.settings.VariantHubSettings
import org.liupack.varianthub.signing.PasswordSafeSecretStore
import org.liupack.varianthub.signing.StoredSecret
import org.liupack.varianthub.validation.BatchBuildValidator
import org.liupack.varianthub.validation.ValidationRequest
import org.liupack.varianthub.validation.ValidationResult
import java.awt.BorderLayout
import java.awt.Dimension
import java.nio.file.Path
import java.time.ZonedDateTime
import javax.swing.JComponent
import javax.swing.JPanel
import javax.swing.JTabbedPane
import javax.swing.SwingUtilities

/**
 * 批量构建对话框：应用与变体 / 签名 / 输出与打包 三页签 + 底部校验栏。
 *
 * @author LiuPack
 */
class BatchBuildDialog(
    private val project: Project,
    /** 结果窗「重跑失败项」传入的预选任务集合。 */
    private val initialSelection: Set<String> = emptySet(),
) : DialogWrapper(project) {

    private val log = Logger.getInstance(BatchBuildDialog::class.java)

    private val discovery: DiscoveryResult = runCatching {
        AndroidTargetDiscovery.forProject(project).discover()
    }.getOrElse { error ->
        log.error("VariantHub: failed to read the Android model", error)
        DiscoveryResult(
            apps = emptyList(),
            issues = listOf(
                Issue(
                    IssueSeverity.ERROR,
                    VariantHubBundle.message("discovery.failed", error.toString()),
                ),
            ),
        )
    }

    private val settings = BuildOutputSettings(outputDir = defaultOutputDir())
    private val signingSettings = SigningSettings()
    private val settingsService = VariantHubSettings.getInstance(project)
    private var restoredSelection: Set<String> = emptySet()
    private val statusLabel = JBLabel()

    private var appVariantPanel: AppVariantPanel? = null
    private var outputPanel: OutputPanel? = null

    /** 最近一次校验结果，供"开始构建"使用。 */
    var lastValidation: ValidationResult? = null
        private set

    init {
        title = VariantHubBundle.message("dialog.title")
        setSize(960, 680)
        loadSettings()
        logDiscovery()
        init()
        appVariantPanel?.applySelection(restoredSelection)
        updateState()
    }

    override fun createCenterPanel(): JComponent {
        val tabs = JTabbedPane()
        val appPanel = AppVariantPanel(discovery, refreshDiscovery = { reDiscover() }) { _, _ ->
            SwingUtilities.invokeLater {
                outputPanel?.updatePreviews()
                updateState()
            }
        }
        appVariantPanel = appPanel
        val outPanel = OutputPanel(
            project = project,
            settings = settings,
            projectName = projectName(),
            selection = { appVariantPanel?.selectedVariants() ?: emptyList() },
            onChanged = { SwingUtilities.invokeLater { updateState() } },
        )
        outputPanel = outPanel

        tabs.addTab(VariantHubBundle.message("ui.tab.appVariants"), appPanel)
        val signPanel = SigningPanel(project, discovery, signingSettings) {
            SwingUtilities.invokeLater { updateState() }
        }
        tabs.addTab(VariantHubBundle.message("ui.tab.signing"), signPanel)
        tabs.addTab(VariantHubBundle.message("ui.tab.output"), outPanel)

        return JPanel(BorderLayout()).apply {
            preferredSize = Dimension(940, 620)
            add(tabs, BorderLayout.CENTER)
            add(createStatusBar(), BorderLayout.SOUTH)
        }
    }

    override fun doOKAction() {
        persistSettings()
        val validation = lastValidation ?: return
        if (validation.hasError) return
        val selected = appVariantPanel?.selectedVariants() ?: return
        val planOutcome = BuildPlanFactory.create(
            projectName = projectName(),
            selected = selected,
            choices = signingSettings.choiceByModule,
            profiles = signingSettings.profiles,
            passwords = signingSettings.passwordByProfile,
            baseDir = project.basePath?.let { java.io.File(it) },
            zipTemplate = settings.zipNameTemplate,
            entryTemplate = settings.entryNameTemplate,
            now = ZonedDateTime.now(),
            groupByApp = settings.groupByApp,
        )
        when (planOutcome) {
            is BuildPlanOutcome.Rejected -> {
                Messages.showErrorDialog(
                    project,
                    planOutcome.issues.joinToString("\n") { it.message },
                    VariantHubBundle.message("build.planRejected"),
                )
            }
            is BuildPlanOutcome.Ready -> {
                val plan = planOutcome.plan
                val target = Path.of(settings.outputDir).resolve(plan.zipName)
                if (java.nio.file.Files.exists(target)) {
                    val overwrite = Messages.showYesNoDialog(
                        project,
                        VariantHubBundle.message("build.zipExists", plan.zipName),
                        VariantHubBundle.message("build.title"),
                        Messages.getQuestionIcon(),
                    )
                    if (overwrite != Messages.YES) return
                }
                close(OK_EXIT_CODE)
                BuildProgressTask(
                    project = project,
                    plan = plan,
                    selectedVariants = selected,
                    settings = settings,
                    gradleRoot = Path.of(project.basePath ?: "."),
                    onFinished = { outcome, zipPath ->
                        BuildResultDialog(project, outcome, zipPath) { failed -> rerunFailed(failed) }.show()
                    },
                ).queue()
            }
        }
    }

    override fun createActions() = arrayOf(
        okAction.apply { putValue(javax.swing.Action.NAME, VariantHubBundle.message("ui.startBuild")) },
        cancelAction.apply { putValue(javax.swing.Action.NAME, VariantHubBundle.message("ui.cancel")) },
    )

    private fun createStatusBar(): JPanel = JPanel(BorderLayout()).apply {
        border = javax.swing.BorderFactory.createEmptyBorder(4, 8, 2, 8)
        add(statusLabel, BorderLayout.WEST)
    }

    private fun placeholder(): JComponent = JPanel(BorderLayout()).apply {
        border = javax.swing.BorderFactory.createEmptyBorder(16, 16, 16, 16)
        add(JBLabel(VariantHubBundle.message("ui.panel.todo")), BorderLayout.NORTH)
    }

    private fun updateState() {
        val selected = appVariantPanel?.selectedVariants() ?: emptyList()
        val result = BatchBuildValidator.validate(
            ValidationRequest(
                projectName = projectName(),
                selected = selected,
                outputDir = Path.of(settings.outputDir.ifBlank { "" }),
                zipTemplate = settings.zipNameTemplate,
                entryTemplate = settings.entryNameTemplate,
                now = ZonedDateTime.now(),
                continueOnFailure = settings.continueOnFailure,
            ),
        )
        lastValidation = result
        val counts = VariantHubBundle.message(
            "ui.status.counts",
            selected.size,
            selected.map { it.assembleTask }.distinct().size,
        )
        val detail = if (result.issues.isEmpty()) {
            VariantHubBundle.message("ui.status.ok", selected.size)
        } else {
            VariantHubBundle.message(
                "ui.status.issues",
                result.errorCount,
                result.warningCount,
                result.issues.first().message,
            )
        }
        statusLabel.text = counts + " · " + detail
        statusLabel.foreground = if (result.hasError) JBColor.RED else JBColor.foreground()
        isOKActionEnabled = !result.hasError && selected.isNotEmpty()
    }

    /** 只重跑失败项：带着失败任务集合重新打开对话框。 */
    private fun rerunFailed(failedTasks: Set<String>) {
        if (failedTasks.isEmpty()) return
        BatchBuildDialog(project, initialSelection = failedTasks).show()
    }

    override fun doCancelAction() {
        persistSettings()
        super.doCancelAction()
    }

    private fun loadSettings() {
        val state = settingsService.state
        SettingsMapper.read(state, discovery, settings, signingSettings)
        if (state.outputDir.isBlank()) settings.outputDir = defaultOutputDir()
        restoredSelection = if (initialSelection.isNotEmpty()) {
            initialSelection
        } else {
            SettingsMapper.selectedTasksFrom(state, discovery)
        }
        val secretStore = PasswordSafeSecretStore(project.basePath ?: projectName())
        signingSettings.profiles.filter { it.rememberPassword }.forEach { profile ->
            runCatching { secretStore.load(profile.id) }
                .getOrNull()
                ?.let { signingSettings.passwordByProfile[profile.id] = it }
        }
    }

    private fun persistSettings() {
        runCatching {
            SettingsMapper.write(
                state = settingsService.state,
                output = settings,
                signing = signingSettings,
                selectedTasks = appVariantPanel?.selectedRows()?.map { it.key }?.toSet() ?: emptySet(),
                discovery = discovery,
            )
            val secretStore = PasswordSafeSecretStore(project.basePath ?: projectName())
            signingSettings.profiles.forEach { profile ->
                val secret = signingSettings.passwordByProfile[profile.id] ?: StoredSecret(null, null)
                runCatching {
                    if (profile.rememberPassword) secretStore.save(profile.id, secret) else secretStore.clear(profile.id)
                }
            }
        }
    }

    private fun reDiscover(): DiscoveryResult =
        runCatching { AndroidTargetDiscovery.forProject(project).discover() }.getOrDefault(discovery)

    private fun projectName(): String = project.name.ifBlank { "project" }

    private fun defaultOutputDir(): String {
        val base = project.basePath ?: return ""
        return Path.of(base, "build", "varianthub").toString()
    }

    private fun logDiscovery() {
        log.info(
            "VariantHub discovery: ${discovery.apps.size} app(s) / ${discovery.variantCount} release variant(s) / " +
                "${discovery.issues.size} issue(s)",
        )
        discovery.apps.forEach { app ->
            log.info("  ${app.modulePath} (${app.moduleName}) -> ${app.variants.joinToString(",") { it.name }}")
        }
        discovery.issues.forEach { issue -> log.info("  [${issue.severity}] ${issue.message}") }
        log.info("VariantHub UI locale: ${VariantHubBundle.resolvedLocale()}")
    }
}
