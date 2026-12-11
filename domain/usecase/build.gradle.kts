plugins {
    id("niupitang.jvm.library")
}

dependencies {
    implementation(project(":domain:model"))
    implementation(project(":domain:engine"))
    implementation(project(":core:common"))
    implementation(libs.kotlinx.coroutines.core)
    implementation("javax.inject:javax.inject:1")

    testImplementation(libs.junit5)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
}
