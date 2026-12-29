plugins {
    id("niupitang.android.library")
    id("niupitang.android.hilt")
}

android {
    namespace = "com.niupitang.widget"
}

dependencies {
    implementation(project(":core:design"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui.graphics)
    implementation(project(":domain:model"))
    implementation(project(":domain:usecase"))
    implementation(project(":core:common"))
    implementation(libs.androidx.appwidget.appcompat)
    implementation(libs.kotlinx.coroutines.android)
}
