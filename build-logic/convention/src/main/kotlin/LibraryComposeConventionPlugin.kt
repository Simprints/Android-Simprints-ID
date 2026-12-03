import com.android.build.api.dsl.LibraryExtension
import common.getLibs
import common.implementation
import common.testImplementation
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

/**
 * Enables Jetpack Compose in a library module (Phase 2 of the Compose migration, see docs/migration/compose-ui.md).
 *
 * Applied explicitly by modules that host Compose UI; `simprints.feature` does not apply it, so modules that are
 * not migrated yet pay no Compose build cost. Also adds the Compose lint checks, which run as part of `lintDebug`.
 */
class LibraryComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            with(pluginManager) {
                apply("simprints.android.library")
                apply("org.jetbrains.kotlin.plugin.compose")
            }

            extensions.configure<LibraryExtension> {
                buildFeatures.compose = true
            }

            val libs = getLibs()
            dependencies {
                val bom = platform(libs.findLibrary("androidX.compose.bom").get())
                add("implementation", bom)
                add("testImplementation", bom)
                add("debugImplementation", bom)

                implementation(libs, "androidX.compose.runtime")
                implementation(libs, "androidX.compose.ui")
                implementation(libs, "androidX.compose.foundation")
                implementation(libs, "androidX.compose.material3")
                implementation(libs, "androidX.compose.ui.tooling.preview")
                implementation(libs, "androidX.lifecycle.runtime.compose")

                add("debugImplementation", libs.findLibrary("androidX.compose.ui.tooling").get())
                // Hosts createComposeRule() content in Robolectric unit tests
                add("debugImplementation", libs.findLibrary("testing.compose.ui.manifest").get())

                testImplementation(libs, "testing.compose.ui.junit4")

                add("lintChecks", libs.findLibrary("lint.compose").get())
            }
        }
    }
}
