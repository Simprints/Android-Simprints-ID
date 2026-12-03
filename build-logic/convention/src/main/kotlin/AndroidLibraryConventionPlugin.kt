import com.android.build.api.dsl.LibraryExtension
import com.android.build.api.variant.HasHostTestsBuilder
import com.android.build.api.variant.HostTestBuilder
import com.android.build.api.variant.LibraryAndroidComponentsExtension
import common.BuildTypes
import common.configureAndroidLibrary
import common.configureDebugModeBuildTypes
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.kotlin

class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            with(pluginManager) {
                apply("com.android.library")

                apply("simprints.ci.jacoco")
            }

            extensions.configure<LibraryExtension> {
                configureAndroidLibrary(this)

                packaging {
                    // remove mockk duplicated files
                    resources.excludes.addAll(
                        listOf(
                            "META-INF/*",
                        ),
                    )
                }

                buildFeatures.buildConfig = true
                buildTypes {
                    // In a library module, we generally don’t need to
                    // add any specific configurations here because the app module handles shrinking,
                    // obfuscation, and signing. Leaving this block empty means the default behavior is inherited.
                    getByName(BuildTypes.RELEASE) {
                    }

                    create(BuildTypes.STAGING) {
                    }

                    getByName(BuildTypes.DEBUG) {
                    }

                    // Mirrors the app `benchmark` build type, so library code (e.g. the Compose UI flag) can be
                    // measured in the minified benchmark app. It is filled from `release` in finalizeDsl below.
                    create(BuildTypes.BENCHMARK) {
                        matchingFallbacks += BuildTypes.RELEASE
                    }
                    configureDebugModeBuildTypes()
                }
            }

            extensions.configure<LibraryAndroidComponentsExtension> {
                // Copy `release` only after module build scripts have added their own release fields and placeholders.
                finalizeDsl { extension ->
                    extension.buildTypes.getByName(BuildTypes.BENCHMARK).initWith(
                        extension.buildTypes.getByName(BuildTypes.RELEASE),
                    )
                }
                // Benchmark builds release code, so it also compiles release-only sources (e.g. infra/camera).
                onVariants(selector().withBuildType(BuildTypes.BENCHMARK)) { variant ->
                    val release = "src/${BuildTypes.RELEASE}"
                    if (file("$release/java").exists()) variant.sources.java?.addStaticSourceDirectory("$release/java")
                    if (file("$release/kotlin").exists()) variant.sources.kotlin?.addStaticSourceDirectory("$release/kotlin")
                    if (file("$release/res").exists()) variant.sources.res?.addStaticSourceDirectory("$release/res")
                    if (file("$release/assets").exists()) variant.sources.assets?.addStaticSourceDirectory("$release/assets")
                }
                // Benchmark variants are only consumed by the :benchmark app build; no host tests needed.
                beforeVariants(selector().withBuildType(BuildTypes.BENCHMARK)) { variantBuilder ->
                    (variantBuilder as? HasHostTestsBuilder)
                        ?.hostTests
                        ?.get(HostTestBuilder.UNIT_TEST_TYPE)
                        ?.enable = false
                }
            }

            dependencies {
                add("androidTestImplementation", kotlin("test"))
                add("testImplementation", kotlin("test"))
            }
        }
    }
}
