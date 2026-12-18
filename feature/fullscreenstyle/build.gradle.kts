plugins {
    id("niupitang.android.feature")
}

android {
    namespace = "com.niupitang.feature.fullscreenstyle"
}

dependencies {
    implementation(libs.androidx.core.ktx)
    testImplementation(libs.junit4)
    testImplementation("org.json:json:20240303")
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
