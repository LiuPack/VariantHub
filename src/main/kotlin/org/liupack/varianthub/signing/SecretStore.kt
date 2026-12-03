/**
 * @author LiuPack
 */
package org.liupack.varianthub.signing

/**
 * 口令存储抽象：生产实现走 IDE PasswordSafe，测试用内存实现。
 *
 * 口令永远不进 settings XML、日志、命令行与 zip。
 */
interface SecretStore {
    fun load(profileId: String): StoredSecret?

    fun save(profileId: String, secret: StoredSecret)

    fun clear(profileId: String)
}
