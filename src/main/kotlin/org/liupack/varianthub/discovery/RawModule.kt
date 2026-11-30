package org.liupack.varianthub.discovery

import java.io.File

/**
 * 从 IDE 模型读出的模块快照，不含任何平台类型，便于单测。
 */
data class RawModule(
    val modulePath: String,
    val moduleName: String,
    val kind: RawModuleKind,
    val signingConfigNames: List<String>,
    val buildFolder: File?,
    val variants: List<RawVariant>,
)