plugins {
    id("niupitang.android.feature")
}

android {
    namespace = "com.niupitang.feature.alarm"
}

dependencies {
    implementation(project(":data:applink"))
    implementation(project(":service:launcher"))
    implementation(project(":service:alarmcore"))
    testImplementation(libs.junit4)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
