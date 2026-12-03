/**
 * @author LiuPack
 */
package org.liupack.varianthub.discovery

/**
 * 一条面向用户的问题说明。
 */
data class Issue(
    val severity: IssueSeverity,
    val message: String,
)
