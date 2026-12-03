/**
 * @author LiuPack
 */
package org.liupack.varianthub.packaging

/**
 * 名称模板渲染：`{var}` 占位替换，未知变量报错并列出可用变量。
 */
object NameTemplate {

    private val PLACEHOLDER = Regex("\\{([A-Za-z0-9_-]+)}")

    fun renderZip(template: String, values: Map<String, String>): TemplateResult =
        finish(render(template, values, TemplateVariables.ZIP), template.endsWith(".zip", ignoreCase = true))

    fun renderEntry(template: String, values: Map<String, String>): TemplateResult =
        render(template, values, TemplateVariables.ENTRY)

    private fun render(
        template: String,
        values: Map<String, String>,
        available: List<String>,
    ): TemplateResult {
        val unknown = PLACEHOLDER.findAll(template)
            .map { it.groupValues[1] }
            .filter { it !in values.keys }
            .distinct()
            .toList()
        if (unknown.isNotEmpty()) return TemplateResult.UnknownVariables(unknown, available)
        val rendered = PLACEHOLDER.replace(template) { match -> values.getValue(match.groupValues[1]) }
        return TemplateResult.Rendered(rendered)
    }

    private fun finish(result: TemplateResult, hasZipExtension: Boolean): TemplateResult {
        if (result !is TemplateResult.Rendered) return result
        if (hasZipExtension) return result
        return TemplateResult.Rendered(result.text + ".zip")
    }
}
