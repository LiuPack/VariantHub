package org.liupack.varianthub.build

import org.liupack.varianthub.model.ApkArtifact
import org.liupack.varianthub.model.ReleaseVariant
import org.liupack.varianthub.util.Sha256
import java.nio.file.Files

/**
 * 由定位结果组装 [ApkArtifact]（大小 / SHA-256 / 未签名标记）。
 *
 * @author LiuPack
 */
object ApkArtifactFactory {

    fun create(variant: ReleaseVariant, located: LocatedApk): ApkArtifact {
        val fileName = located.file.fileName.toString()
        return ApkArtifact(
            app = variant.app,
            variant = variant.name,
            applicationId = variant.applicationId,
            versionName = variant.versionName,
            versionCode = variant.versionCode,
            file = located.file,
            bytes = Files.size(located.file),
            sha256 = Sha256.of(located.file),
            signed = !fileName.lowercase().endsWith("-unsigned.apk"),
            source = located.source.name.lowercase(),
        )
    }
}
