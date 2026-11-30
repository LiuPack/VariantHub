package org.liupack.varianthub.build

import org.liupack.varianthub.signing.SigningInjection

/**
 * 一次批量构建的完整计划（纯数据，可直接单测）。
 */
data class BuildPlan(
    val tasks: List<String>,
    val injections: List<SigningInjection>,
    /** secrets.properties 的内容：`<secretKey>.storePassword` / `.keyPassword`。 */
    val secrets: Map<String, String>,
    val zipName: String,
    val entryNames: List<String>,
)
