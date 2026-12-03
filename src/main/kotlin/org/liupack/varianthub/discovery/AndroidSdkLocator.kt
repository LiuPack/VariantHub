package org.liupack.varianthub.discovery

import com.intellij.openapi.project.Project
import java.io.File

/**
 * 从 IDE 的 Android 设置里取 SDK 路径（唯一接触 `com.android.tools.idea.sdk` 的地方）。
 *
 * @author LiuPack
 */
object AndroidSdkLocator {

    fun sdkRoot(project: Project? = null): File? =
        runCatching { com.android.tools.idea.sdk.IdeSdks.getInstance().androidSdkPath }
            .getOrNull()
            ?.takeIf { it.isDirectory }
}
