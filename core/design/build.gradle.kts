plugins {
    id("niupitang.android.library")
    id("niupitang.android.compose")
}

android {
    namespace = "com.niupitang.core.design"
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":domain:model"))
    implementation(project(":domain:engine"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    testImplementation(libs.junit4)
    androidTestImplementation(libs.androidx.test.junit)
}
