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
    pluginConfiguration {
        ideaVersion {
            sinceBuild = "262"
            untilBuild = "262.*"
        }
    }

    // 跳过搜索选项索引，减少构建时间与字符串依赖
    buildSearchableOptions = false
}
