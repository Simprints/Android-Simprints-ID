plugins {
    id("simprints.feature")
    id("simprints.library.compose")
    id("simprints.library.kotlinSerialization") // @Serializable Navigation 3 keys
    id("simprints.testing.screenshot")
    id("kotlin-parcelize")
}

android {
    namespace = "com.simprints.feature.dashboard"
}

dependencies {
    implementation(project(":infra:events"))
    implementation(project(":infra:event-sync"))
    implementation(project(":infra:config-store"))
    implementation(project(":infra:sync"))
    implementation(project(":infra:enrolment-records:repository"))
    implementation(project(":infra:images"))
    implementation(project(":infra:auth-store"))
    implementation(project(":infra:auth-logic"))
    implementation(project(":infra:recent-user-activity"))

    implementation(project(":feature:consent"))
    implementation(project(":feature:login"))
    implementation(project(":feature:troubleshooting"))
    implementation(project(":feature:module-selector"))
    implementation(project(":feature:storage-alert"))
    // Data Generator is a test-only feature, only included in debug builds
    debugImplementation(project(":testing:data-generator"))

    implementation(libs.kotlin.serialization)

    // SettingsSwitchesStore keeps the default SharedPreferences file of the legacy preference screens
    implementation(libs.androidX.ui.preference)

    // Compose UI and in-module Navigation 3
    implementation(project(":infra:compose-common"))
    implementation(libs.androidX.navigation3.runtime)
    implementation(libs.androidX.navigation3.ui)
    implementation(libs.androidX.lifecycle.viewmodel.navigation3)
    implementation(libs.androidX.hilt.lifecycle.viewmodel.compose)
    implementation(libs.androidX.compose.adaptive)
}
