package org.liupack.varianthub.ui

import org.liupack.varianthub.model.SigningChoice
import org.liupack.varianthub.model.SigningProfile
import org.liupack.varianthub.signing.StoredSecret

/**
 * 签名页的可变状态（持久化在 T5.8 完成）。
 *
 * 口令只存在于 [passwordByProfile]（内存），勾选"记住密码"时才写入 IDE 凭据库。
 *
 * @author LiuPack
 */
class SigningSettings {
    val profiles: MutableList<SigningProfile> = mutableListOf()
    val passwordByProfile: MutableMap<String, StoredSecret> = mutableMapOf()
    val choiceByModule: MutableMap<String, SigningChoice> = mutableMapOf()

    fun choiceFor(modulePath: String): SigningChoice = choiceByModule[modulePath] ?: SigningChoice.Project

    fun profileById(id: String?): SigningProfile? = profiles.firstOrNull { it.id == id }
}
