package org.liupack.varianthub.packaging

/**
 * 模板渲染结果。
 *
 * @author LiuPack
 */
sealed interface TemplateResult {
    data class Rendered(val text: String) : TemplateResult

    data class UnknownVariables(
        val unknown: List<String>,
        val available: List<String>,
    ) : TemplateResult
}
