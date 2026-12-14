import java.util.Properties
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

plugins {
    id("niupitang.jvm.library")
    alias(libs.plugins.kotlin.serialization)
}

val versionProperties = Properties().apply {
    rootProject.file("version.properties").inputStream().use(::load)
}
val appVersionCode = versionProperties.getProperty("VERSION_CODE")?.trim()?.toIntOrNull()
    ?: error("version.properties 缺少合法的 VERSION_CODE")
val appVersionName = versionProperties.getProperty("VERSION_NAME")?.trim()?.takeIf(String::isNotEmpty)
    ?: error("version.properties 缺少 VERSION_NAME")

val generatedAppVersionDir = layout.buildDirectory.dir("generated/source/appVersion")
val generateAppVersion by tasks.registering {
    inputs.file(rootProject.file("version.properties"))
    outputs.dir(generatedAppVersionDir)
    doLast {
        val output = generatedAppVersionDir.get()
            .file("com/niupitang/core/common/AppVersion.kt")
            .asFile
        output.parentFile.mkdirs()
        output.writeText(
            """
            package com.niupitang.core.common

            object AppVersion {
                const val NAME = "${appVersionName.replace("\\", "\\\\").replace("\"", "\\\"")}"
                const val CODE = $appVersionCode
            }
            """.trimIndent() + "\n",
        )
    }
}

extensions.configure<KotlinJvmProjectExtension> {
    sourceSets.getByName("main").kotlin.srcDir(generateAppVersion)
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    implementation("javax.inject:javax.inject:1")
    testImplementation(libs.junit5)
}
