plugins {
    id("niupitang.android.library")
    id("niupitang.android.hilt")
}

android {
    namespace = "com.niupitang.core.datastore"
}

dependencies {
    implementation(project(":domain:model"))
    implementation(project(":core:common"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
}
