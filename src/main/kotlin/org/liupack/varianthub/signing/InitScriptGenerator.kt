/**
 * @author LiuPack
 */
package org.liupack.varianthub.signing

/**
 * 生成 Gradle init 脚本（Groovy）：在 afterEvaluate 里把 signingConfig 注入到 release 构建类型。
 *
 * 硬性约束：脚本内**不含任何口令**，只含模块路径、keystore 路径、alias、布尔开关，
 * 口令通过 `-Pvh.secretsFile` 指向的临时 properties 文件在运行时读取。
 */
object InitScriptGenerator {

    private const val CONFIG_NAME = "vhRelease"

    fun generate(injections: List<SigningInjection>, generatedAt: String = ""): String = buildString {
        val stamp = if (generatedAt.isBlank()) "" else "（$generatedAt）"
        appendLine("// VariantHub 生成的签名注入脚本$stamp，不含任何口令。")
        appendLine("// 口令经 -Pvh.secretsFile 指向的临时 properties 文件读取，构建结束即删除。")
        appendLine("import groovy.lang.MissingPropertyException")
        appendLine()
        appendLine("def _vhSecrets = new Properties()")
        appendLine("def _vhSecretsPath = gradle.startParameter.projectProperties['vh.secretsFile']")
        appendLine("if (_vhSecretsPath != null) {")
        appendLine("    new File(_vhSecretsPath).withInputStream { _vhSecrets.load(it) }")
        appendLine("}")
        appendLine()
        if (injections.isEmpty()) {
            appendLine("def _vhModules = [:]")
        } else {
            appendLine("def _vhModules = [")
            for (injection in injections) {
                append("        '").append(escape(injection.modulePath)).append("': [").appendLine()
                append("                secretKey: '").append(escape(injection.secretKey)).append("',").appendLine()
                append("                storeFile: '").append(escape(injection.storeFile)).append("',").appendLine()
                append("                storeType: ").append(groovyStringOrNull(injection.storeType)).append(",").appendLine()
                append("                keyAlias: '").append(escape(injection.keyAlias)).append("',").appendLine()
                append("                v1: ").append(injection.v1).append(",").appendLine()
                append("                v2: ").append(injection.v2).append(",").appendLine()
                append("                overrideFlavors: ").append(injection.overrideFlavors).append(",").appendLine()
                append("        ],").appendLine()
            }
            appendLine("]")
        }
        appendLine()
        append(MODULES_BLOCK)
    }

    /** Groovy 单引号字符串转义：反斜杠、单引号与控制字符。 */
    fun escape(value: String): String = buildString {
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '\'' -> append("\\'")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
    }

    private fun groovyStringOrNull(value: String?): String {
        val trimmed = value?.trim()
        if (trimmed.isNullOrEmpty() || trimmed.equals("AUTO", ignoreCase = true)) return "null"
        return "'" + escape(trimmed) + "'"
    }

    private val MODULES_BLOCK = """
|allprojects { proj ->
|    proj.afterEvaluate {
|        if (!proj.plugins.hasPlugin('com.android.application')) return
|        def cfg = _vhModules[proj.path]
|        if (cfg == null) return
|        def android = proj.extensions.getByName('android')
|        def sc = android.signingConfigs.findByName('$CONFIG_NAME')
|        if (sc == null) { sc = android.signingConfigs.create('$CONFIG_NAME') }
|        sc.storeFile = new File(cfg.storeFile)
|        if (cfg.storeType != null) { sc.storeType = cfg.storeType }
|        sc.storePassword = _vhSecrets.getProperty(cfg.secretKey + '.storePassword')
|        sc.keyAlias = cfg.keyAlias
|        sc.keyPassword = _vhSecrets.getProperty(cfg.secretKey + '.keyPassword')
|        try {
|            sc.v1SigningEnabled = cfg.v1
|            sc.v2SigningEnabled = cfg.v2
|        } catch (MissingPropertyException ignored) {
|            sc.enableV1Signing(cfg.v1)
|            sc.enableV2Signing(cfg.v2)
|        }
|        android.buildTypes.getByName('release').signingConfig = sc
|        if (cfg.overrideFlavors) {
|            android.productFlavors.all { it.signingConfig = sc }
|        }
|        logger.lifecycle('VariantHub: injected release signing config $CONFIG_NAME into ' + proj.path)
|    }
|}
""".trimMargin()
}
