plugins {
    id("niupitang.android.library")
    id("niupitang.android.hilt")
}

android {
    namespace = "com.niupitang.service.location"
}

dependencies {
    implementation(project(":domain:model"))
    implementation(project(":core:common"))
    implementation(project(":service:alarmcore"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
}
