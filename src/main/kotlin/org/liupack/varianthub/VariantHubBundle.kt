package org.liupack.varianthub

import com.intellij.AbstractBundle

/**
 * 界面字符串资源入口，对应 resources/messages/VariantHubBundle.properties。
 */
object VariantHubBundle : AbstractBundle("messages.VariantHubBundle") {
    fun message(key: String, vararg params: Any): String = getMessage(key, *params)
}
