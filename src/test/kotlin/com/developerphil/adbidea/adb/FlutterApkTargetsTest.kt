package com.developerphil.adbidea.adb

import com.developerphil.adbidea.adb.command.launcherActivityFromOutput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Files
import java.nio.file.Path

class FlutterApkTargetsTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun findsFlutterBuildAndUsesFlavorApplicationIds() {
        val root = flutterRoot()
        writeOutput(root, "build/app/outputs/apk/free/debug", "com.example.free.debug", "freeDebug")
        writeOutput(root, "android/app/build/outputs/apk/pro/debug", "com.example.pro", "proDebug")
        assertEquals(
            listOf(FlutterApkTarget("com.example.free.debug", "freeDebug"), FlutterApkTarget("com.example.pro", "proDebug")),
            findFlutterApkTargets(root)
        )
    }

    @Test fun deduplicatesIdenticalTargetsAndIgnoresMissingApksOrBadMetadata() {
        val root = flutterRoot()
        writeOutput(root, "build/app/outputs/apk/debug", "com.example.debug", "debug")
        writeOutput(root, "android/app/build/outputs/apk/debug", "com.example.debug", "debug")
        writeOutput(root, "build/app/outputs/apk/release", "com.example.release", "release", createApk = false)
        writeOutput(root, "build/app/outputs/apk/unsafe", "com.example;bad", "unsafe")
        val corrupt = root.resolve("build/app/outputs/apk/corrupt")
        Files.createDirectories(corrupt)
        Files.writeString(corrupt.resolve("output-metadata.json"), "{broken")
        assertEquals(listOf(FlutterApkTarget("com.example.debug", "debug")), findFlutterApkTargets(root))
    }

    @Test fun doesNotTreatAnOrdinaryAndroidProjectAsFlutter() {
        val root = temporary.newFolder().toPath()
        Files.createDirectories(root.resolve("android"))
        Files.createFile(root.resolve("android/settings.gradle"))
        writeOutput(root, "android/app/build/outputs/apk/debug", "com.example.debug", "debug")
        assertEquals(emptyList<FlutterApkTarget>(), findFlutterApkTargets(root))
    }

    @Test fun resolvesOnlyLauncherMatchingTheExactAppPackage() {
        val app = "com.example.app.debug"
        assertEquals(".MainActivity", launcherActivityFromOutput(listOf("priority=0", "$app/.MainActivity"), app))
        assertNull(launcherActivityFromOutput(listOf("com.example.other/.Launcher", "No activity found"), app))
        assertNull(launcherActivityFromOutput(listOf("$app/.MainActivity bad"), app))
    }

    private fun flutterRoot(): Path {
        val root = temporary.newFolder().toPath()
        Files.createDirectories(root.resolve("android"))
        Files.writeString(root.resolve("pubspec.yaml"), "name: sample")
        Files.createFile(root.resolve("android/settings.gradle.kts"))
        return root
    }

    private fun writeOutput(root: Path, relative: String, id: String, variant: String, createApk: Boolean = true) {
        val directory = Files.createDirectories(root.resolve(relative))
        Files.writeString(directory.resolve("output-metadata.json"), """
            {"artifactType":{"type":"APK"},"applicationId":"$id","variantName":"$variant","elements":[{"outputFile":"app.apk"}]}
        """.trimIndent())
        if (createApk) Files.createFile(directory.resolve("app.apk"))
    }
}
