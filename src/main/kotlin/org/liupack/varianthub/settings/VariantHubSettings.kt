package org.liupack.varianthub.settings

import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.util.xmlb.annotations.XCollection

/**
 * 项目级设置：存 `.idea/variantHub.xml`。
 *
 * **口令绝不进这里** —— 口令只在 IDE PasswordSafe（勾选"记住密码"时）或本次内存中。
 *
 * @author LiuPack
 */
@Service(Service.Level.PROJECT)
@State(name = "VariantHubSettings", storages = [Storage("variantHub.xml")])
class VariantHubSettings : PersistentStateComponent<VariantHubSettings.Snapshot> {

    private var snapshot = Snapshot()

    override fun getState(): Snapshot = snapshot

    override fun loadState(state: Snapshot) {
        snapshot = state
    }

    /** XML 状态根。字段都有默认值，旧版本缺字段时自动取默认。 */
    class Snapshot {
        var zipNameTemplate: String = DEFAULT_ZIP_TEMPLATE
        var entryNameTemplate: String = DEFAULT_ENTRY_TEMPLATE
        var outputDir: String = ""
        var continueOnFailure: Boolean = true
        var packPartial: Boolean = true
        var groupByApp: Boolean = false
        var verifySignatures: Boolean = false
        var includeMappings: Boolean = false
        var includeChecksums: Boolean = false
        var compression: String = "STORED"
        var offline: Boolean = false
        var extraGradleArgs: String = ""

        @XCollection(elementName = "profile", style = XCollection.Style.v2)
        var profiles: MutableList<ProfileState> = mutableListOf()

        @XCollection(elementName = "signing", style = XCollection.Style.v2)
        var appSigning: MutableList<AppSigningState> = mutableListOf()

        @XCollection(elementName = "app", style = XCollection.Style.v2)
        var selections: MutableList<SelectionState> = mutableListOf()
    }

    class ProfileState {
        var id: String = ""
        var name: String = ""
        var storeFile: String = ""
        var storeType: String = "AUTO"
        var keyAlias: String = ""
        var v1: Boolean = true
        var v2: Boolean = true
        var rememberPassword: Boolean = true
    }

    class AppSigningState {
        var modulePath: String = ""
        /** PLUGIN / PROJECT / UNSIGNED */
        var mode: String = "PROJECT"
        var profileId: String = ""
    }

    class SelectionState {
        var modulePath: String = ""

        @XCollection(elementName = "variant", style = XCollection.Style.v2)
        var variants: MutableList<String> = mutableListOf()
    }

    companion object {
        const val DEFAULT_ZIP_TEMPLATE = "{projectName}-{version}-{yyyyMMdd}-{HHmm}.zip"
        const val DEFAULT_ENTRY_TEMPLATE = "{app}-{variant}-{versionName}.apk"

        fun getInstance(project: Project): VariantHubSettings = project.service()
    }
}
