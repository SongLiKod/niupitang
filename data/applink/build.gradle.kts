plugins {
    id("niupitang.android.library")
    id("niupitang.android.hilt")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.niupitang.data.applink"
}

dependencies {
    implementation(project(":domain:model"))
    implementation(project(":core:common"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
}
