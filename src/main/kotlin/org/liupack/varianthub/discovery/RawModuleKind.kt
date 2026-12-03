/**
 * @author LiuPack
 */
package org.liupack.varianthub.discovery

/**
 * 模块类型（只保留发现层关心的粒度，隔离平台枚举）。
 */
enum class RawModuleKind {
    APPLICATION,
    LIBRARY,
    OTHER,
}
