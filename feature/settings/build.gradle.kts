plugins {
    id("niupitang.android.feature")
}

android {
    namespace = "com.niupitang.feature.settings"
}

dependencies {
    implementation(project(":data:applink"))
    implementation(project(":service:alarmcore"))
    implementation(project(":service:launcher"))
    implementation(project(":service:location"))
    testImplementation(libs.junit4)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
