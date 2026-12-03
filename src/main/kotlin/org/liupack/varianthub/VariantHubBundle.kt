package org.liupack.varianthub

import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.text.MessageFormat
import java.util.Locale
import java.util.Properties
import java.util.concurrent.ConcurrentHashMap

/**
 * 界面字符串资源入口。
 *
 * 语言跟随 **IDE 的本地化设置**：
 * - IDE 使用默认语言（英文、未安装语言包）→ 基础英文包；
 * - IDE 装了中文语言包并切到中文 → `_zh_CN`。
 *
 * 注意两处坑（已实测）：
 * 1. 不能用 JVM 默认 locale —— 英文 IDE + 中文系统时会误判成中文；
 * 2. 不用 `java.util.ResourceBundle` —— 平台对它做过补丁，会忽略传入 locale。
 *    这里直接按文件名读 UTF-8 properties。
 *
 * @author LiuPack
 */
object VariantHubBundle {

    private const val BASE_RESOURCE = "messages/VariantHubBundle.properties"
    private const val CHINESE_RESOURCE = "messages/VariantHubBundle_zh_CN.properties"

    private val cache = ConcurrentHashMap<String, Properties>()

    fun message(key: String, vararg params: Any): String = messageFor(uiLocale(), key, *params)

    /** 仅用于测试/诊断：当前生效的 UI 语言（默认语言为英文）。 */
    fun resolvedLocale(): Locale = uiLocale()

    /** 指定语言取文案（测试用；生产走 [message]）。 */
    fun messageFor(locale: Locale, key: String, vararg params: Any): String {
        val properties = cache.computeIfAbsent(locale.language) { loadProperties(resourceFor(locale)) }
        val raw = properties.getProperty(key) ?: key
        return if (params.isEmpty()) raw else MessageFormat.format(raw, *params)
    }

    /** IDE 的本地化语言；默认语言（英文、无语言包）返回英文。 */
    private fun uiLocale(): Locale =
        runCatching { com.intellij.l10n.LocalizationUtil.getLocaleOrNullForDefault() }
            .getOrNull()
            ?: Locale.ENGLISH

    private fun resourceFor(locale: Locale): String =
        if (locale.language.equals("zh", ignoreCase = true)) CHINESE_RESOURCE else BASE_RESOURCE

    private fun loadProperties(resource: String): Properties {
        val stream = VariantHubBundle::class.java.classLoader.getResourceAsStream(resource)
            ?: return if (resource != BASE_RESOURCE) loadProperties(BASE_RESOURCE) else Properties()
        return Properties().apply {
            stream.use { load(InputStreamReader(it, StandardCharsets.UTF_8)) }
        }
    }
}
