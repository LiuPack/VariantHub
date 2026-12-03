package org.liupack.varianthub.signing

/**
 * 一个 profile 的两条口令。为 null 表示未保存。
 *
 * @author LiuPack
 */
data class StoredSecret(
    val storePassword: String?,
    val keyPassword: String?,
) {
    val isEmpty: Boolean get() = storePassword.isNullOrEmpty() && keyPassword.isNullOrEmpty()
}
