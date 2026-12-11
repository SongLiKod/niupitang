plugins {
    id("niupitang.android.library")
    id("niupitang.android.hilt")
}

android {
    namespace = "com.niupitang.service.launcher"
}

dependencies {
    implementation(project(":domain:model"))
    implementation(project(":domain:engine"))
    implementation(project(":data:applink"))
    implementation(project(":core:common"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
}
