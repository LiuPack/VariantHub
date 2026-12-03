package org.liupack.varianthub.signing

import com.intellij.credentialStore.CredentialAttributes
import com.intellij.credentialStore.Credentials
import com.intellij.credentialStore.generateServiceName
import com.intellij.ide.passwordSafe.PasswordSafe

/**
 * 生产实现：每个 profile 在 IDE 凭据库里占两条记录（storePassword / keyPassword）。
 *
 * service 名带工程路径，避免多工程互相覆盖；用户名为 profileId。
 *
 * @author LiuPack
 */
class PasswordSafeSecretStore(private val projectPath: String) : SecretStore {

    override fun load(profileId: String): StoredSecret? {
        val store = read(attributes(profileId, STORE_KIND))
        val key = read(attributes(profileId, KEY_KIND))
        if (store == null && key == null) return null
        return StoredSecret(storePassword = store, keyPassword = key)
    }

    override fun save(profileId: String, secret: StoredSecret) {
        write(attributes(profileId, STORE_KIND), profileId, secret.storePassword)
        write(attributes(profileId, KEY_KIND), profileId, secret.keyPassword)
    }

    override fun clear(profileId: String) {
        PasswordSafe.instance.set(attributes(profileId, STORE_KIND), null)
        PasswordSafe.instance.set(attributes(profileId, KEY_KIND), null)
    }

    private fun attributes(profileId: String, kind: String): CredentialAttributes =
        CredentialAttributes(generateServiceName(SERVICE, "$projectPath|$profileId|$kind"), profileId)

    private fun read(attributes: CredentialAttributes): String? =
        PasswordSafe.instance.getPassword(attributes)?.takeIf { it.isNotEmpty() }

    private fun write(attributes: CredentialAttributes, profileId: String, value: String?) {
        if (value.isNullOrEmpty()) {
            PasswordSafe.instance.set(attributes, null)
        } else {
            PasswordSafe.instance.set(attributes, Credentials(profileId, value))
        }
    }

    private companion object {
        const val SERVICE = "VariantHub"
        const val STORE_KIND = "store"
        const val KEY_KIND = "key"
    }
}
