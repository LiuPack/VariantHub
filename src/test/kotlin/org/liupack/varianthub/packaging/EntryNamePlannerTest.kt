package org.liupack.varianthub.packaging

import org.junit.Assert.assertEquals
import org.junit.Test
import org.liupack.varianthub.model.ApkArtifact
import org.liupack.varianthub.model.ReleaseVariant
import java.io.File
import java.nio.file.Path

/**
 * @author LiuPack
 */
class EntryNamePlannerTest {

    private fun variant(app: String, name: String) = ReleaseVariant(
        app = app,
        name = name,
        buildType = "release",
        flavors = listOf("free"),
        displayName = name,
        assembleTask = ":$app:assemble$name",
        applicationId = "com.example.$app",
        versionName = "1.2.3",
        versionCode = 10203,
        signedByProject = true,
        buildFolder = File("build/$app"),
        modulePath = ":$app",
    )

    private fun artifact(app: String, name: String) = ApkArtifact(
        app = app,
        variant = name,
        applicationId = "com.example.$app",
        versionName = "1.2.3",
        versionCode = 10203,
        file = Path.of("build/$app/$name.apk"),
        bytes = 1,
        sha256 = "0".repeat(64),
        signed = true,
        source = "metadata",
    )

    @Test
    fun keepsSameVariantNameInDifferentAppsApart() {
        val selected = listOf(variant("appOne", "freeRelease"), variant("appTwo", "freeRelease"))
        val planned = listOf("appOne/free-release.apk", "appTwo/free-release.apk")
        val artifacts = listOf(artifact("appOne", "freeRelease"), artifact("appTwo", "freeRelease"))

        val names = EntryNamePlanner.plan(selected, planned, artifacts)

        assertEquals("appOne/free-release.apk", names[artifacts[0]])
        assertEquals("appTwo/free-release.apk", names[artifacts[1]])
    }

    @Test
    fun appendsSuffixForDuplicatePlannedNames() {
        val selected = listOf(variant("appOne", "freeRelease"), variant("appOne", "proRelease"))
        val planned = listOf("same.apk", "same.apk")
        val artifacts = listOf(artifact("appOne", "freeRelease"), artifact("appOne", "proRelease"))

        val names = EntryNamePlanner.plan(selected, planned, artifacts)

        assertEquals("same.apk", names[artifacts[0]])
        assertEquals("same-2.apk", names[artifacts[1]])
    }

    @Test
    fun fallsBackWhenArtifactIsNotInSelection() {
        val selected = listOf(variant("appOne", "freeRelease"))
        val names = EntryNamePlanner.plan(selected, listOf("appOne/x.apk"), listOf(artifact("appTwo", "freeRelease")))
        assertEquals("freeRelease.apk", names.values.single())
    }

    @Test
    fun keepsArtifactOrder() {
        val selected = listOf(variant("appOne", "aRelease"), variant("appTwo", "bRelease"))
        val artifacts = listOf(artifact("appTwo", "bRelease"), artifact("appOne", "aRelease"))
        val names = EntryNamePlanner.plan(selected, listOf("a.apk", "b.apk"), artifacts)
        assertEquals(listOf("b.apk", "a.apk"), names.values.toList())
    }
}
