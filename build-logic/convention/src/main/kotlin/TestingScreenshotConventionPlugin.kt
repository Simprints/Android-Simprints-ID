import io.github.takahirom.roborazzi.RoborazziExtension
import common.getLibs
import common.testImplementation
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

/**
 * Roborazzi screenshot tests on Robolectric (Compose migration reference screenshots, see docs/migration/compose-ui.md).
 *
 * Reference images live in `src/test/screenshots` and are committed.
 * - Record: `./gradlew :<module>:recordRoborazziDebug`
 * - Compare (writes diffs to build/outputs/roborazzi): `./gradlew :<module>:compareRoborazziDebug`
 * - Verify (fails on diff): `./gradlew :<module>:verifyRoborazziDebug`
 * Plain `testDebugUnitTest` runs screenshot tests without recording or verifying.
 */
class TestingScreenshotConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            with(pluginManager) {
                apply("simprints.testing.unit")
                apply("io.github.takahirom.roborazzi")
            }

            extensions.configure<RoborazziExtension> {
                outputDir.set(layout.projectDirectory.dir("src/test/screenshots"))
            }

            val libs = getLibs()
            dependencies {
                testImplementation(libs, "testing.roborazzi.core")
                testImplementation(libs, "testing.roborazzi.junit")
            }
            // Composable capture (`captureRoboImage { ... }`) for modules that use Compose
            pluginManager.withPlugin("org.jetbrains.kotlin.plugin.compose") {
                dependencies { testImplementation(libs, "testing.roborazzi.compose") }
            }
        }
    }
}
