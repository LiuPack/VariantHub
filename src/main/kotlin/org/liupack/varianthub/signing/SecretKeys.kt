/**
 * @author LiuPack
 */
package org.liupack.varianthub.signing

/**
 * secrets.properties 的键命名，生成脚本与写文件必须共用。
 */
object SecretKeys {
    fun secretKey(modulePath: String): String =
        modulePath.trim().trim(':').replace(':', '_').ifBlank { "root" }

    fun storePasswordKey(modulePath: String): String = secretKey(modulePath) + ".storePassword"

    fun keyPasswordKey(modulePath: String): String = secretKey(modulePath) + ".keyPassword"
}
