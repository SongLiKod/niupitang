plugins {
    id("niupitang.android.feature")
}

android {
    namespace = "com.niupitang.feature.tasks"
}

dependencies {
    implementation(project(":data:applink"))
    implementation(project(":service:alarmcore"))
    implementation(project(":service:launcher"))
    testImplementation(libs.junit4)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
