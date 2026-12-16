package com.developerphil.adbidea.adb

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import kotlin.io.path.name

internal data class FlutterApkTarget(val applicationId: String, val variant: String) {
    override fun toString() = "$variant — $applicationId"
}

private val applicationIdPattern = Regex("[A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z][A-Za-z0-9_]*)+")
internal fun isAndroidApplicationId(value: String): Boolean = applicationIdPattern.matches(value)

private val variantPattern = Regex("[A-Za-z0-9_]+")

internal fun isFlutterAndroidRoot(root: Path): Boolean =
    Files.isRegularFile(root.resolve("pubspec.yaml")) &&
        listOf("settings.gradle", "settings.gradle.kts").any { Files.isRegularFile(root.resolve("android/$it")) }

internal fun findFlutterApkTargets(root: Path): List<FlutterApkTarget> {
    if (!isFlutterAndroidRoot(root)) return emptyList()
    return listOf("build/app/outputs/apk", "android/app/build/outputs/apk")
        .flatMap { relative ->
            val outputs = root.resolve(relative)
            if (!Files.isDirectory(outputs, NOFOLLOW_LINKS)) return@flatMap emptyList()
            runCatching {
                Files.walk(outputs, 4).use { paths ->
                    paths.filter { it.name == "output-metadata.json" && Files.isRegularFile(it, NOFOLLOW_LINKS) }
                        .map { readFlutterApkTarget(it) }
                        .filter { it != null }
                        .toList()
                        .filterNotNull()
                }
            }.getOrDefault(emptyList())
        }.distinct().sortedWith(compareBy({ it.variant }, { it.applicationId }))
}

private fun readFlutterApkTarget(metadata: Path): FlutterApkTarget? = runCatching {
    if (Files.size(metadata) > 128_000) return null
    val json = Files.newBufferedReader(metadata).use { JsonParser.parseReader(it).asJsonObject }
    if (json.getAsJsonObject("artifactType").string("type") != "APK") return null
    val id = json.string("applicationId")?.takeIf(::isAndroidApplicationId) ?: return null
    val variant = json.string("variantName")?.takeIf(variantPattern::matches) ?: return null
    val apkExists = json.getAsJsonArray("elements").any { element ->
        val name = element.asJsonObject.string("outputFile")
        name != null && Regex("[^/\\\\]+\\.apk").matches(name) &&
            Files.isRegularFile(metadata.resolveSibling(name), NOFOLLOW_LINKS)
    }
    if (apkExists) FlutterApkTarget(id, variant) else null
}.getOrNull()

private fun JsonObject.string(key: String): String? =
    get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString

internal fun flutterApplicationIdHint(root: Path): String? {
    val scripts = listOf("android/app/build.gradle", "android/app/build.gradle.kts")
        .map(root::resolve)
        .filter { Files.isRegularFile(it, NOFOLLOW_LINKS) }
    val script = scripts.singleOrNull() ?: return null
    return runCatching {
        if (Files.size(script) > 128_000) null else literalFlutterApplicationId(Files.readString(script))
    }.getOrNull()
}

// Only prefill a literal; Gradle's resolved model and APK metadata always win.
// Do not infer a variant from source when Gradle can change the package.
internal fun literalFlutterApplicationId(source: String): String? {
    if (source.contains("\"\"\"") || source.contains("'''")) return null
    val content = source.replace(Regex("/\\*[\\s\\S]*?\\*/"), "")
        .lineSequence().filterNot { it.trimStart().startsWith("//") }.joinToString("\n")
    if (Regex("\\b(productFlavors|applicationIdSuffix|androidComponents|applicationVariants)\\b").containsMatchIn(content)) {
        return null
    }
    if (Regex("\\bapplicationId\\b").findAll(content).count() != 1) return null
    if (!Regex("\\bdefaultConfig\\s*\\{").containsMatchIn(content)) return null
    val literal = Regex("""(?m)^\s*applicationId\s*(?:=\s*)?(["'])([A-Za-z][\w.]*)\1\s*(?:;\s*)?(?://.*)?$""")
    return literal.find(content)?.groupValues?.get(2)?.takeIf(::isAndroidApplicationId)
}
