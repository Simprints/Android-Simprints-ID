package common

import com.android.build.api.dsl.LibraryBuildType
import com.android.build.api.dsl.LibraryExtension
import com.android.build.api.variant.BuildConfigField
import com.android.build.api.variant.LibraryAndroidComponentsExtension
import org.gradle.api.NamedDomainObjectContainer
import org.gradle.api.Project
import org.gradle.kotlin.dsl.apply
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.extra
import java.io.File

fun NamedDomainObjectContainer<LibraryBuildType>.configureDebugModeBuildTypes() {
    getByName(BuildTypes.RELEASE) {
        buildConfigField("Boolean", "DEBUG_MODE", "false")
    }
    getByName(BuildTypes.STAGING) {
        buildConfigField("Boolean", "DEBUG_MODE", "true")
    }
    getByName(BuildTypes.DEBUG) {
        buildConfigField("Boolean", "DEBUG_MODE", "true")
    }
}

fun Project.configureDbEncryptionBuild() {
    apply(from = "${rootDir}${File.separator}build-logic${File.separator}build_properties.gradle.kts")
    val props = extra.properties
    val propDbEncrypted = props["DB_ENCRYPTION"] as Boolean

    extensions.configure<LibraryExtension> {
        buildTypes {
            getByName(BuildTypes.RELEASE) {
                buildConfigField("Boolean", "DB_ENCRYPTION", "$propDbEncrypted")
            }

            getByName(BuildTypes.STAGING) {
                buildConfigField("Boolean", "DB_ENCRYPTION", "$propDbEncrypted")
            }

            getByName(BuildTypes.DEBUG) {
                // Set false only if running tests
                val isTestTask = gradle.startParameter.taskNames.any {
                    it.contains("test", ignoreCase = true) || it.contains("connected", ignoreCase = true)
                }

                val dbEncryptionValue = if (isTestTask) "false" else "$propDbEncrypted"
                buildConfigField("Boolean", "DB_ENCRYPTION", dbEncryptionValue)
            }
        }
    }
}

fun NamedDomainObjectContainer<LibraryBuildType>.configureCloudAccessBuildTypes() {
    getByName(BuildTypes.RELEASE) {
        buildConfigField("String", "CLOUD_PROJECT_ID", CloudParams.RELEASE_CLOUD_PROJECT_ID)
    }
    getByName(BuildTypes.STAGING) {
        buildConfigField("String", "CLOUD_PROJECT_ID", CloudParams.STAGING_CLOUD_PROJECT_ID)
    }
    getByName(BuildTypes.DEBUG) {
        buildConfigField("String", "CLOUD_PROJECT_ID", CloudParams.DEV_CLOUD_PROJECT_ID)
    }
}

fun NamedDomainObjectContainer<LibraryBuildType>.configureNetworkBuildTypes() {
    getByName(BuildTypes.RELEASE) {
        buildConfigField("String", "BASE_URL_PREFIX", "\"prod\"")
    }
    getByName(BuildTypes.STAGING) {
        buildConfigField("String", "BASE_URL_PREFIX", "\"staging\"")
    }
    getByName(BuildTypes.DEBUG) {
        buildConfigField("String", "BASE_URL_PREFIX", "\"dev\"")
    }
}

/**
 * Generates `BuildConfig.COMPOSE_UI_ENABLED` for Phase 2 of the Compose migration (see docs/migration/compose-ui.md §1).
 *
 * - `release`: always `false`.
 * - `debug`, `staging`, `benchmark`: `true` only when the Gradle property `simprints.compose.<module>` is `true`,
 *   where `<module>` is the module path without the leading colon and with colons replaced by dashes,
 *   e.g. `-Psimprints.compose.feature-dashboard=true`.
 */
fun Project.configureComposeUiFlag() {
    val propertyName = composeUiFlagPropertyName()
    val flagEnabled = providers
        .gradleProperty(propertyName)
        .map { it.toBoolean() }
        .orElse(false)

    extensions.configure<LibraryAndroidComponentsExtension> {
        onVariants { variant ->
            val value = if (variant.buildType == BuildTypes.RELEASE) {
                providers.provider { false }
            } else {
                flagEnabled
            }
            variant.buildConfigFields?.put(
                COMPOSE_UI_FLAG_FIELD,
                // Primitive `boolean`, so the field is a compile-time constant and flag branches are folded at compile time.
                value.map { BuildConfigField("boolean", it.toString(), "Set with -P$propertyName=true") },
            )
        }
    }
}

internal fun Project.composeUiFlagPropertyName(): String = "simprints.compose." + path.removePrefix(":").replace(':', '-')

private const val COMPOSE_UI_FLAG_FIELD = "COMPOSE_UI_ENABLED"
