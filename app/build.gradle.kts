import java.util.Properties

plugins {
    id("niupitang.android.application")
    id("niupitang.android.compose")
    id("niupitang.android.hilt")
    alias(libs.plugins.kotlin.serialization)
}

val versionProperties = Properties().apply {
    rootProject.file("version.properties").inputStream().use(::load)
}
val appVersionCode = versionProperties.getProperty("VERSION_CODE")?.trim()?.toIntOrNull()
    ?: error("version.properties 缺少合法的 VERSION_CODE")
val appVersionName = versionProperties.getProperty("VERSION_NAME")?.trim()?.takeIf(String::isNotEmpty)
    ?: error("version.properties 缺少 VERSION_NAME")

android {
    namespace = "com.niupitang.app"
    defaultConfig {
        applicationId = "com.niupitang.app"
        versionCode = appVersionCode
        versionName = appVersionName
        vectorDrawables.useSupportLibrary = true
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug {
            applicationIdSuffix = ".debug"
        }
    }
    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "META-INF/LICENSE*")
    }
}

dependencies {
    implementation(project(":core:design"))
    implementation(project(":core:common"))
    implementation(project(":core:datastore"))
    implementation(project(":data:database"))
    implementation(project(":data:repository"))
    implementation(project(":data:applink"))
    implementation(project(":domain:model"))
    implementation(project(":domain:engine"))
    implementation(project(":domain:usecase"))
    implementation(project(":feature:today"))
    implementation(project(":feature:tasks"))
    implementation(project(":feature:log"))
    implementation(project(":feature:settings"))
    implementation(project(":feature:alarm"))
    implementation(project(":feature:fullscreenstyle"))
    implementation(project(":service:alarmcore"))
    implementation(project(":service:launcher"))
    implementation(project(":service:location"))
    implementation(project(":widget"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.splashscreen)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.coil.compose)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit4)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
