import com.android.build.api.dsl.LibraryExtension
import common.addDefaultRobolectricConfig
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

private const val UNIT_TEST_MAX_HEAP = "1g"

class TestingUnitConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            with(pluginManager) {
                apply("simprints.android.library")
            }
            extensions.configure<LibraryExtension> {
                defaultConfig.testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

                testOptions {
                    unitTests.isReturnDefaultValues = true
                    unitTests.isIncludeAndroidResources = true
                    unitTests.all { testTask ->
                        addDefaultRobolectricConfig(target, testTask)
                        // Gradle's 512 MB default runs out once Compose UI and screenshot tests load more than one
                        // Robolectric SDK in the same test JVM.
                        testTask.maxHeapSize = UNIT_TEST_MAX_HEAP
                    }
                }
            }

            dependencies {
                add("testImplementation", project(":infra:test-tools"))
            }
        }
    }
}
