import org.jetbrains.intellij.platform.gradle.TestFrameworkType

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.changelog")
    id("org.jetbrains.intellij.platform")
}

dependencies {
    testImplementation(libs.junit)

    intellijPlatform {
        androidStudio("2026.2.2.11")
        testFramework(TestFrameworkType.Platform)

        bundledPlugin("org.jetbrains.kotlin")
        bundledPlugin("org.jetbrains.android")
    }
}

kotlin {
    jvmToolchain(25)
}

// 可选 E2E：把 -PvhE2e* 转发到测试 JVM（进程环境在 daemon / 配置缓存下不可靠）
tasks.test {
    listOf("vhE2eProject", "vhE2eTask", "vhE2eJavaHome", "vhE2eKeystore").forEach { key ->
        providers.gradleProperty(key).orNull?.let { systemProperty("varianthub.$key", it) }
    }
}

intellijPlatform {
    // 目标 IDE 固定 AI-262：只要「插件结构合法 + 兼容性通过」即视为验证通过；
    // deprecated / scheduled-for-removal / internal API 使用记录为告警，不阻断构建。
    pluginVerification {
        failureLevel = listOf(
            org.jetbrains.intellij.platform.gradle.tasks.VerifyPluginTask.FailureLevel.INVALID_PLUGIN,
            org.jetbrains.intellij.platform.gradle.tasks.VerifyPluginTask.FailureLevel.COMPATIBILITY_PROBLEMS,
        )
    }

    pluginConfiguration {
        ideaVersion {
            sinceBuild = "262"
            untilBuild = "262.*"
        }

        // 发布到 Marketplace 时，change notes 取 CHANGELOG.md 中与 version 对应的段落
        changeNotes = provider {
            val version = providers.gradleProperty("version").get()
            runCatching {
                changelog.renderItem(changelog.get(version), org.jetbrains.changelog.Changelog.OutputType.HTML)
            }.getOrElse { "" }
        }
    }

    // 跳过搜索选项索引，减少构建时间与字符串依赖
    buildSearchableOptions = false
}
