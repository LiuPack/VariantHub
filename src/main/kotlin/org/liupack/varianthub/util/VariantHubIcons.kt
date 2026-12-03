package org.liupack.varianthub.util

import com.intellij.openapi.util.IconLoader
import javax.swing.Icon

/**
 * 插件用到的图标。资源在 `src/main/resources/icons`，`_dark` 后缀由平台按主题自动选用。
 *
 * @author LiuPack
 */
object VariantHubIcons {

    /** 菜单与工具窗入口图标（16×16）。 */
    @JvmField
    val BatchBuild: Icon = IconLoader.getIcon("/icons/batchBuild.svg", VariantHubIcons::class.java)
}
