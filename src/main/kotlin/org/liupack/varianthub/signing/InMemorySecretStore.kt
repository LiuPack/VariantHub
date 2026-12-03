/**
 * @author LiuPack
 */
package org.liupack.varianthub.signing

/**
 * 内存实现：单测使用；也用于"不记住口令"的本次会话。
 */
class InMemorySecretStore : SecretStore {
    private val secrets = mutableMapOf<String, StoredSecret>()

    override fun load(profileId: String): StoredSecret? = secrets[profileId]

    override fun save(profileId: String, secret: StoredSecret) {
        if (secret.isEmpty) {
            secrets.remove(profileId)
        } else {
            secrets[profileId] = secret
        }
    }

    override fun clear(profileId: String) {
        secrets.remove(profileId)
    }
}
