/**
 * @author LiuPack
 */
package org.liupack.varianthub.packaging

/**
 * 模板可用变量（用于校验提示与 UI 列表）。
 */
object TemplateVariables {
    val ZIP = listOf(
        "projectName",
        "version",
        "buildType",
        "yyyyMMdd",
        "HHmm",
        "yyyyMMdd-HHmmss",
        "count",
    )

    val ENTRY = listOf(
        "app",
        "modulePath",
        "variant",
        "flavors",
        "buildType",
        "versionName",
        "versionCode",
        "applicationId",
        "index",
    )
}
