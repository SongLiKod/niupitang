plugins {
    id("niupitang.android.library")
    id("niupitang.android.hilt")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.niupitang.data.repository"
}

dependencies {
    implementation(project(":domain:model"))
    implementation(project(":domain:engine"))
    implementation(project(":data:database"))
    implementation(project(":core:common"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.room.ktx)
    implementation(libs.kotlinx.serialization.json)
}
