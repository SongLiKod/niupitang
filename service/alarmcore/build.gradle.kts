plugins {
    id("niupitang.android.library")
    id("niupitang.android.hilt")
    id("niupitang.android.compose")
}

android {
    namespace = "com.niupitang.service.alarmcore"
}

dependencies {
    implementation(project(":domain:model"))
    implementation(project(":domain:engine"))
    implementation(project(":domain:usecase"))
    implementation(project(":data:repository"))
    implementation(project(":core:common"))
    implementation(project(":core:design"))
    implementation(project(":service:launcher"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.work.runtime)
}
