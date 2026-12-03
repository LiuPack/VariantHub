package org.liupack.varianthub.signing

import org.liupack.varianthub.model.AppTarget
import org.liupack.varianthub.model.SigningProfile
import org.liupack.varianthub.model.SigningProfile.Companion.STORE_TYPE_AUTO
import java.util.UUID

/**
 * 把工程里已有的 signingConfig 转成插件 profile。
 *
 * **只导入路径与 alias，绝不导入口令**（口令仍需在签名页填写或由 PasswordSafe 提供）。
 *
 * @author LiuPack
 */
object ProjectSigningImporter {

    fun importFrom(apps: List<AppTarget>): List<SigningProfile> {
        val seen = HashSet<String>()
        val result = mutableListOf<SigningProfile>()
        for (app in apps) {
            for (config in app.projectSigningConfigs) {
                val storeFile = config.storeFile.trim()
                if (storeFile.isEmpty()) continue
                val dedupeKey = storeFile.lowercase() + "|" + config.keyAlias.trim().lowercase()
                if (!seen.add(dedupeKey)) continue
                result += SigningProfile(
                    id = UUID.randomUUID().toString(),
                    name = app.moduleName + "-" + config.name,
                    storeFile = storeFile,
                    storeType = STORE_TYPE_AUTO,
                    keyAlias = config.keyAlias.trim(),
                    v1 = true,
                    v2 = true,
                    rememberPassword = false,
                )
            }
        }
        return result
    }
}
