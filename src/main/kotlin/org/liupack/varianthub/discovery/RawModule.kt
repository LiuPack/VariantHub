package org.liupack.varianthub.discovery

import java.io.File

/**
 * 从 IDE 模型读出的模块快照，不含任何平台类型，便于单测。
 *
 * [ideModuleName] 是 IntelliJ 模块名（可能带 `.main` / `.unitTest` 源集后缀），
 * [moduleName] 是从 Gradle 路径推导的短名（`appThree`），用于展示。
 *
 * @author LiuPack
 */
data class RawModule(
    val modulePath: String,
    val moduleName: String,
    val ideModuleName: String,
    val kind: RawModuleKind,
    val signingConfigNames: List<String>,
    val signingConfigs: List<RawSigningConfig> = emptyList(),
    val buildFolder: File?,
    val variants: List<RawVariant>,
)
