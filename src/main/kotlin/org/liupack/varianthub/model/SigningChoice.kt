package org.liupack.varianthub.model

/**
 * 每个 app 的签名方式。
 *
 * @author liuxin5690@ystpay.cn
 * @since 2026/11/30
 */
sealed class SigningChoice {
    /** 使用插件内指定的签名 profile。 */
    data class Plugin(val profileId: String) : SigningChoice()

    /** 复用项目自身的 release signingConfig（不注入）。 */
    data object Project : SigningChoice()

    /** 允许未签名产物。 */
    data object Unsigned : SigningChoice()
}
