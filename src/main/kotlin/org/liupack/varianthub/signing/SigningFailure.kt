/**
 * @author LiuPack
 */
package org.liupack.varianthub.signing

/**
 * 签名校验失败的分类，用于界面本地化文案与自动化断言。
 */
enum class SigningFailure {
    STORE_FILE_MISSING,
    NOT_A_FILE,
    UNREADABLE,
    UNSUPPORTED_STORE_TYPE,
    STORE_PASSWORD_MISSING,
    WRONG_STORE_PASSWORD,
    KEY_PASSWORD_MISSING,
    ALIAS_MISSING,
    WRONG_KEY_PASSWORD,
    NOT_A_CERTIFICATE,
    EXPIRED_CERTIFICATE,
    UNKNOWN,
}
