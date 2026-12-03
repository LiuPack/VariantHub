/**
 * @author LiuPack
 */
package org.liupack.varianthub.model

/**
 * 一个签名配置（profile）。口令不在此模型中：口令只存 IDE PasswordSafe / 本次内存。
 */
data class SigningProfile(
    val id: String,
    val name: String,
    val storeFile: String,
    val storeType: String = STORE_TYPE_AUTO,
    val keyAlias: String = "",
    val v1: Boolean = true,
    val v2: Boolean = true,
    val rememberPassword: Boolean = true,
) {
    /** storeType 为 AUTO 时由校验器按扩展名 / 逐个尝试探测。 */
    val effectiveStoreType: String? get() = storeType.trim().uppercase().takeIf { it.isNotEmpty() && it != STORE_TYPE_AUTO }

    companion object {
        const val STORE_TYPE_AUTO = "AUTO"

        fun create(name: String = ""): SigningProfile = SigningProfile(
            id = java.util.UUID.randomUUID().toString(),
            name = name,
            storeFile = "",
        )
    }
}
