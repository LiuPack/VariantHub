package org.liupack.varianthub

import java.text.MessageFormat
import java.util.Locale
import java.util.ResourceBundle

/**
 * 界面字符串资源入口。
 *
 * **按 IDE 的 UI 语言**选择资源包（`_zh_CN` / 基础英文），而不是 JVM 默认 locale ——
 * 否则系统是中文、IDE 是英文时会错误地显示中文。
 */
object VariantHubBundle {

    private const val BASE_NAME = "messages.VariantHubBundle"

    private val bundle: ResourceBundle by lazy { loadBundle(uiLocale()) }

    fun message(key: String, vararg params: Any): String {
        val raw = if (bundle.containsKey(key)) bundle.getString(key) else key
        return if (params.isEmpty()) raw else MessageFormat.format(raw, *params)
    }

    /** 仅用于测试/诊断：当前用于解析资源包的 locale。 */
    fun resolvedLocale(): Locale = uiLocale()

    private fun uiLocale(): Locale =
        runCatching { com.intellij.l10n.LocalizationUtil.defaultLocale }
            .getOrElse { Locale.getDefault() }

    private fun loadBundle(locale: Locale): ResourceBundle {
        val loader = VariantHubBundle::class.java.classLoader
        return runCatching { ResourceBundle.getBundle(BASE_NAME, locale, loader) }
            .getOrElse { ResourceBundle.getBundle(BASE_NAME, Locale.ENGLISH, loader) }
    }
}
