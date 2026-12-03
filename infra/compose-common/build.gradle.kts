plugins {
    id("simprints.infra")
    id("simprints.library.compose")
    id("simprints.testing.screenshot")
}

android {
    namespace = "com.simprints.infra.composecommon"
}

dependencies {
    implementation(project(":infra:resources"))

    implementation(libs.androidX.ui.fragment)
    // Up and overflow icons shared with the XML toolbars
    implementation(libs.androidX.appcompat)
    implementation(libs.androidX.compose.ui.text.googleFonts)

    // Compose essentials every Compose module needs from this module's public API
    api(platform(libs.androidX.compose.bom))
    api(libs.androidX.compose.ui)
    api(libs.androidX.compose.foundation)
    api(libs.androidX.compose.material3)
    api(libs.androidX.lifecycle.runtime.compose)

    // The legacy AndroidX Preference rows the preference components are measured against (SimPreferenceMetricsTest)
    testImplementation(libs.androidX.ui.preference)
}
