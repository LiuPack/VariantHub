/**
 * @author LiuPack
 */
package org.liupack.varianthub

/**
 * 插件自身信息。
 *
 * 版本号刻意用常量而不是 `PluginManager.getPlugin(...)`：后者被标记为内部 API + 已废弃，
 * 会在 verifyPlugin 里产生告警。该常量与 `gradle.properties` 的一致性由单元测试保证。
 */
object VariantHubInfo {
    const val VERSION = "1.0.0"
}
