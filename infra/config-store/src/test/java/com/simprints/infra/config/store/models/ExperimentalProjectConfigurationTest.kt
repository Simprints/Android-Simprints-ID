package com.simprints.infra.config.store.models

import com.google.common.truth.Truth.*
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.ALLOW_CONFIRMING_GUIDS_NOT_IN_CALLBACK
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.DISABLE_SUBJECT_POOL_VALIDATION
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.FACE_AUTO_CAPTURE_IMAGING_DURATION_MILLIS
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.FACE_AUTO_CAPTURE_IMAGING_DURATION_MILLIS_DEFAULT
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.FACE_AUTO_CAPTURE_IMAGING_DURATION_MILLIS_MAX
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.FACE_AUTO_CAPTURE_IMAGING_DURATION_MILLIS_MIN
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.FALLBACK_TO_COMMCARE_THRESHOLD_DAYS
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.FALLBACK_TO_COMMCARE_THRESHOLD_DAYS_DEFAULT
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.MFID_LIGHTING_CONDITIONS_ASSESSMENT_ENABLED
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_BRIGHTNESS
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_BRIGHTNESS_DEFAULT
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_BRIGHTNESS_MAX
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_BRIGHTNESS_MIN
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_SENSITIVITY
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_SENSITIVITY_DEFAULT
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_SENSITIVITY_MAX
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_SENSITIVITY_MIN
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.MFID_LIGHTING_CONDITIONS_ASSESSMENT_HIGH_BRIGHTNESS
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.MFID_LIGHTING_CONDITIONS_ASSESSMENT_HIGH_BRIGHTNESS_DEFAULT
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.MFID_LIGHTING_CONDITIONS_ASSESSMENT_HIGH_BRIGHTNESS_MAX
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.MFID_LIGHTING_CONDITIONS_ASSESSMENT_HIGH_BRIGHTNESS_MIN
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_BRIGHTNESS
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_BRIGHTNESS_DEFAULT
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_BRIGHTNESS_MAX
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_BRIGHTNESS_MIN
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_CONTRAST
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_CONTRAST_DEFAULT
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_CONTRAST_MAX
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_CONTRAST_MIN
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.MFID_LIGHTING_CONDITIONS_ASSESSMENT_PADDING
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.MFID_LIGHTING_CONDITIONS_ASSESSMENT_PADDING_DEFAULT
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.MFID_LIGHTING_CONDITIONS_ASSESSMENT_PADDING_MAX
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.MFID_LIGHTING_CONDITIONS_ASSESSMENT_PADDING_MIN
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.RECORDS_DB_MIGRATION_FROM_REALM_TO_ROOM_DEFAULT_MAX_RETRIES
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.RECORDS_DB_MIGRATION_FROM_REALM_TO_ROOM_ENABLED
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.RECORDS_DB_MIGRATION_FROM_REALM_TO_ROOM_MAX_RETRIES
import com.simprints.infra.config.store.models.FaceConfiguration.SpoofCheckMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test

internal class ExperimentalProjectConfigurationTest {
    @Test
    fun `check disable pool validation flag correctly`() {
        mapOf(
            // Value not present
            emptyMap<String, JsonElement>() to false,
            // Value not boolean
            mapOf(DISABLE_SUBJECT_POOL_VALIDATION to JsonPrimitive(1)) to false,
            // Value present and FALSE
            mapOf(DISABLE_SUBJECT_POOL_VALIDATION to JsonPrimitive(false)) to false,
            // Value present and TRUE
            mapOf(DISABLE_SUBJECT_POOL_VALIDATION to JsonPrimitive(true)) to true,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).disableSubjectPoolValidation).isEqualTo(result)
        }
    }

    @Test
    fun `check face auto capture imaging duration flag correctly`() {
        mapOf(
            // Value not present
            emptyMap<String, JsonElement>() to FACE_AUTO_CAPTURE_IMAGING_DURATION_MILLIS_DEFAULT,
            // Value not int
            mapOf(FACE_AUTO_CAPTURE_IMAGING_DURATION_MILLIS to JsonPrimitive(true)) to FACE_AUTO_CAPTURE_IMAGING_DURATION_MILLIS_DEFAULT,
            // Value present and lesser than min
            mapOf(FACE_AUTO_CAPTURE_IMAGING_DURATION_MILLIS to JsonPrimitive(0)) to FACE_AUTO_CAPTURE_IMAGING_DURATION_MILLIS_MIN,
            // Value present and greater than max
            mapOf(FACE_AUTO_CAPTURE_IMAGING_DURATION_MILLIS to JsonPrimitive(60_001)) to FACE_AUTO_CAPTURE_IMAGING_DURATION_MILLIS_MAX,
            // Value present and within the range
            mapOf(FACE_AUTO_CAPTURE_IMAGING_DURATION_MILLIS to JsonPrimitive(1_000)) to 1_000L,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).faceAutoCaptureImagingDurationMillis).isEqualTo(result)
        }
    }

    @Test
    fun `check records DB migration flag correctly`() {
        mapOf(
            // Value not present
            emptyMap<String, JsonElement>() to false,
            // Value not boolean
            mapOf(RECORDS_DB_MIGRATION_FROM_REALM_TO_ROOM_ENABLED to JsonPrimitive(1)) to false,
            // Value present and FALSE
            mapOf(RECORDS_DB_MIGRATION_FROM_REALM_TO_ROOM_ENABLED to JsonPrimitive(false)) to false,
            // Value present and TRUE
            mapOf(RECORDS_DB_MIGRATION_FROM_REALM_TO_ROOM_ENABLED to JsonPrimitive(true)) to true,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).recordsDbMigrationFromRealmEnabled).isEqualTo(result)
        }
    }

    @Test
    fun `check records DB migration max retries parsed correctly`() {
        mapOf(
            // Value not present
            emptyMap<String, JsonElement>() to RECORDS_DB_MIGRATION_FROM_REALM_TO_ROOM_DEFAULT_MAX_RETRIES,
            // Value not int
            mapOf(RECORDS_DB_MIGRATION_FROM_REALM_TO_ROOM_MAX_RETRIES to JsonPrimitive(true)) to
                RECORDS_DB_MIGRATION_FROM_REALM_TO_ROOM_DEFAULT_MAX_RETRIES,
            // Value is int
            mapOf(RECORDS_DB_MIGRATION_FROM_REALM_TO_ROOM_MAX_RETRIES to JsonPrimitive(3)) to 3,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).recordsDbMigrationFromRealmMaxRetries).isEqualTo(result)
        }
    }

    @Test
    fun `check fallback to CommCare threshold days correctly`() {
        mapOf(
            // Value not present
            emptyMap<String, JsonElement>() to FALLBACK_TO_COMMCARE_THRESHOLD_DAYS_DEFAULT,
            // Value not int
            mapOf(FALLBACK_TO_COMMCARE_THRESHOLD_DAYS to JsonPrimitive(true)) to FALLBACK_TO_COMMCARE_THRESHOLD_DAYS_DEFAULT,
            mapOf(FALLBACK_TO_COMMCARE_THRESHOLD_DAYS to JsonPrimitive(0)) to 0L,
            mapOf(FALLBACK_TO_COMMCARE_THRESHOLD_DAYS to JsonPrimitive(1)) to 1L,
            mapOf(FALLBACK_TO_COMMCARE_THRESHOLD_DAYS to JsonPrimitive(5)) to 5L,
            // Value present and exactly at default
            mapOf(FALLBACK_TO_COMMCARE_THRESHOLD_DAYS to JsonPrimitive(3)) to 3L,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).fallbackToCommCareThresholdDays).isEqualTo(result)
        }
    }

    @Test
    fun `check ocr use high res flag correctly`() {
        mapOf(
            emptyMap<String, JsonElement>() to true,
            mapOf(ExperimentalProjectConfiguration.OCR_USE_HIGH_RES to JsonPrimitive(1)) to true,
            mapOf(ExperimentalProjectConfiguration.OCR_USE_HIGH_RES to JsonPrimitive(false)) to false,
            mapOf(ExperimentalProjectConfiguration.OCR_USE_HIGH_RES to JsonPrimitive(true)) to true,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).ocrUseHighRes).isEqualTo(result)
        }
    }

    @Test
    fun `check ocr keep high res detail flag correctly`() {
        mapOf(
            emptyMap<String, JsonElement>() to true,
            mapOf(ExperimentalProjectConfiguration.OCR_KEEP_HIGH_RES_DETAIL to JsonPrimitive(1)) to true,
            mapOf(ExperimentalProjectConfiguration.OCR_KEEP_HIGH_RES_DETAIL to JsonPrimitive(false)) to false,
            mapOf(ExperimentalProjectConfiguration.OCR_KEEP_HIGH_RES_DETAIL to JsonPrimitive(true)) to true,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).ocrKeepHighResDetail).isEqualTo(result)
        }
    }

    @Test
    fun `check ocr captures value correctly`() {
        val expectedOcrCaptures = 10
        mapOf(
            emptyMap<String, JsonElement>() to ExperimentalProjectConfiguration.OCR_CAPTURES_DEFAULT,
            mapOf(ExperimentalProjectConfiguration.OCR_CAPTURES to JsonPrimitive(true))
                to ExperimentalProjectConfiguration.OCR_CAPTURES_DEFAULT,
            mapOf(ExperimentalProjectConfiguration.OCR_CAPTURES to JsonPrimitive(expectedOcrCaptures)) to expectedOcrCaptures,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).ocrCaptures).isEqualTo(result)
        }
    }

    @Test
    fun `check ocr read fayda barcode flag correctly`() {
        mapOf(
            emptyMap<String, JsonElement>() to false,
            mapOf(ExperimentalProjectConfiguration.OCR_READ_FAYDA_BARCODE to JsonPrimitive(1)) to false,
            mapOf(ExperimentalProjectConfiguration.OCR_READ_FAYDA_BARCODE to JsonPrimitive(false)) to false,
            mapOf(ExperimentalProjectConfiguration.OCR_READ_FAYDA_BARCODE to JsonPrimitive(true)) to true,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).ocrReadFaydaBarcode).isEqualTo(result)
        }
    }

    @Test
    fun `check allow confirming GUIDs not in callback flag correctly`() {
        mapOf(
            // Value not present
            emptyMap<String, JsonElement>() to false,
            // Value not boolean
            mapOf(ALLOW_CONFIRMING_GUIDS_NOT_IN_CALLBACK to JsonPrimitive(1)) to false,
            // Value present and FALSE
            mapOf(ALLOW_CONFIRMING_GUIDS_NOT_IN_CALLBACK to JsonPrimitive(false)) to false,
            // Value present and TRUE
            mapOf(ALLOW_CONFIRMING_GUIDS_NOT_IN_CALLBACK to JsonPrimitive(true)) to true,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).allowConfirmingGuidsNotInCallback).isEqualTo(result)
        }
    }

    @Test
    fun `check MFID lighting conditions assessment enabled flag correctly`() {
        mapOf(
            // Value not present
            emptyMap<String, JsonElement>() to false,
            // Value not boolean
            mapOf(MFID_LIGHTING_CONDITIONS_ASSESSMENT_ENABLED to JsonPrimitive(1)) to false,
            // Value present and FALSE
            mapOf(MFID_LIGHTING_CONDITIONS_ASSESSMENT_ENABLED to JsonPrimitive(false)) to false,
            // Value present and TRUE
            mapOf(MFID_LIGHTING_CONDITIONS_ASSESSMENT_ENABLED to JsonPrimitive(true)) to true,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).mfidLightingConditionsAssessmentEnabled).isEqualTo(result)
        }
    }

    @Test
    fun `check MFID lighting conditions assessment padding parsed correctly`() {
        mapOf(
            // Value not present
            emptyMap<String, JsonElement>() to MFID_LIGHTING_CONDITIONS_ASSESSMENT_PADDING_DEFAULT,
            // Value not int
            mapOf(MFID_LIGHTING_CONDITIONS_ASSESSMENT_PADDING to JsonPrimitive(true)) to
                MFID_LIGHTING_CONDITIONS_ASSESSMENT_PADDING_DEFAULT,
            // Value present and lesser than min
            mapOf(MFID_LIGHTING_CONDITIONS_ASSESSMENT_PADDING to JsonPrimitive(-1)) to
                MFID_LIGHTING_CONDITIONS_ASSESSMENT_PADDING_MIN,
            // Value present and greater than max
            mapOf(MFID_LIGHTING_CONDITIONS_ASSESSMENT_PADDING to JsonPrimitive(31)) to
                MFID_LIGHTING_CONDITIONS_ASSESSMENT_PADDING_MAX,
            // Value present and within the range
            mapOf(MFID_LIGHTING_CONDITIONS_ASSESSMENT_PADDING to JsonPrimitive(12)) to 12,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).mfidLightingConditionsAssessmentPadding).isEqualTo(result)
        }
    }

    @Test
    fun `check MFID lighting conditions assessment low contrast parsed correctly`() {
        mapOf(
            // Value not present
            emptyMap<String, JsonElement>() to MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_CONTRAST_DEFAULT,
            // Value not int
            mapOf(MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_CONTRAST to JsonPrimitive(true)) to
                MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_CONTRAST_DEFAULT,
            // Value present and lesser than min
            mapOf(MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_CONTRAST to JsonPrimitive(-1)) to
                MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_CONTRAST_MIN,
            // Value present and greater than max
            mapOf(MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_CONTRAST to JsonPrimitive(51)) to
                MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_CONTRAST_MAX,
            // Value present and within the range
            mapOf(MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_CONTRAST to JsonPrimitive(22)) to 22,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).mfidLightingConditionsAssessmentLowContrast).isEqualTo(result)
        }
    }

    @Test
    fun `check MFID lighting conditions assessment low brightness parsed correctly`() {
        mapOf(
            // Value not present
            emptyMap<String, JsonElement>() to MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_BRIGHTNESS_DEFAULT,
            // Value not int
            mapOf(MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_BRIGHTNESS to JsonPrimitive(true)) to
                MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_BRIGHTNESS_DEFAULT,
            // Value present and lesser than min
            mapOf(MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_BRIGHTNESS to JsonPrimitive(-1)) to
                MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_BRIGHTNESS_MIN,
            // Value present and greater than max
            mapOf(MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_BRIGHTNESS to JsonPrimitive(51)) to
                MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_BRIGHTNESS_MAX,
            // Value present and within the range
            mapOf(MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_BRIGHTNESS to JsonPrimitive(24)) to 24,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).mfidLightingConditionsAssessmentLowBrightness).isEqualTo(result)
        }
    }

    @Test
    fun `check MFID lighting conditions assessment high brightness parsed correctly`() {
        mapOf(
            // Value not present
            emptyMap<String, JsonElement>() to MFID_LIGHTING_CONDITIONS_ASSESSMENT_HIGH_BRIGHTNESS_DEFAULT,
            // Value not int
            mapOf(MFID_LIGHTING_CONDITIONS_ASSESSMENT_HIGH_BRIGHTNESS to JsonPrimitive(true)) to
                MFID_LIGHTING_CONDITIONS_ASSESSMENT_HIGH_BRIGHTNESS_DEFAULT,
            // Value present and lesser than min
            mapOf(MFID_LIGHTING_CONDITIONS_ASSESSMENT_HIGH_BRIGHTNESS to JsonPrimitive(49)) to
                MFID_LIGHTING_CONDITIONS_ASSESSMENT_HIGH_BRIGHTNESS_MIN,
            // Value present and greater than max
            mapOf(MFID_LIGHTING_CONDITIONS_ASSESSMENT_HIGH_BRIGHTNESS to JsonPrimitive(101)) to
                MFID_LIGHTING_CONDITIONS_ASSESSMENT_HIGH_BRIGHTNESS_MAX,
            // Value present and within the range
            mapOf(MFID_LIGHTING_CONDITIONS_ASSESSMENT_HIGH_BRIGHTNESS to JsonPrimitive(87)) to 87,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).mfidLightingConditionsAssessmentHighBrightness).isEqualTo(result)
        }
    }

    @Test
    fun `check MFID lighting conditions assessment glare brightness parsed correctly`() {
        mapOf(
            // Value not present
            emptyMap<String, JsonElement>() to MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_BRIGHTNESS_DEFAULT,
            // Value not int
            mapOf(MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_BRIGHTNESS to JsonPrimitive(true)) to
                MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_BRIGHTNESS_DEFAULT,
            // Value present and lesser than min
            mapOf(MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_BRIGHTNESS to JsonPrimitive(49)) to
                MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_BRIGHTNESS_MIN,
            // Value present and greater than max
            mapOf(MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_BRIGHTNESS to JsonPrimitive(101)) to
                MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_BRIGHTNESS_MAX,
            // Value present and within the range
            mapOf(MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_BRIGHTNESS to JsonPrimitive(88)) to 88,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).mfidLightingConditionsAssessmentGlareBrightness).isEqualTo(result)
        }
    }

    @Test
    fun `check MFID lighting conditions assessment glare sensitivity parsed correctly`() {
        mapOf(
            // Value not present
            emptyMap<String, JsonElement>() to MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_SENSITIVITY_DEFAULT,
            // Value not int
            mapOf(MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_SENSITIVITY to JsonPrimitive(true)) to
                MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_SENSITIVITY_DEFAULT,
            // Value present and lesser than min
            mapOf(MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_SENSITIVITY to JsonPrimitive(0)) to
                MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_SENSITIVITY_MIN,
            // Value present and greater than max
            mapOf(MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_SENSITIVITY to JsonPrimitive(21)) to
                MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_SENSITIVITY_MAX,
            // Value present and within the range
            mapOf(MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_SENSITIVITY to JsonPrimitive(9)) to 9,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).mfidLightingConditionsAssessmentGlareSensitivity).isEqualTo(result)
        }
    }

    @Test
    fun `check minimal free space requirement value parsed correctly`() {
        mapOf(
            emptyMap<String, JsonElement>() to ExperimentalProjectConfiguration.MINIMUM_FREE_SPACE_MB_DEFAULT,
            mapOf(ExperimentalProjectConfiguration.MINIMUM_FREE_SPACE_MB to JsonPrimitive(true))
                to ExperimentalProjectConfiguration.MINIMUM_FREE_SPACE_MB_DEFAULT,
            mapOf(ExperimentalProjectConfiguration.MINIMUM_FREE_SPACE_MB to JsonPrimitive(1000)) to 1000,
            mapOf(ExperimentalProjectConfiguration.MINIMUM_FREE_SPACE_MB to JsonPrimitive(-20)) to 0,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).minimumFreeSpaceMb).isEqualTo(result)
        }
    }

    @Test
    fun `check use balanced location accuracy value parsed correctly`() {
        mapOf(
            emptyMap<String, JsonElement>() to false,
            mapOf(ExperimentalProjectConfiguration.USE_BALANCED_LOCATION_ACCURACY to JsonPrimitive(2)) to false,
            mapOf(ExperimentalProjectConfiguration.USE_BALANCED_LOCATION_ACCURACY to JsonPrimitive(false)) to false,
            mapOf(ExperimentalProjectConfiguration.USE_BALANCED_LOCATION_ACCURACY to JsonPrimitive(true)) to true,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).useBalancedLocationAccuracy).isEqualTo(result)
        }
    }

    @Test
    fun `check mfid default skip reason parsed correctly`() {
        assertThat(ExperimentalProjectConfiguration(emptyMap()).mfidDefaultSkipReason).isNull()
        assertThat(
            ExperimentalProjectConfiguration(
                mapOf(ExperimentalProjectConfiguration.MFID_DEFAULT_SKIP_REASON to JsonPrimitive("")),
            ).mfidDefaultSkipReason,
        ).isNull()
        assertThat(
            ExperimentalProjectConfiguration(
                mapOf(ExperimentalProjectConfiguration.MFID_DEFAULT_SKIP_REASON to JsonPrimitive("project_reason")),
            ).mfidDefaultSkipReason,
        ).isEqualTo("project_reason")
    }

    @Test
    fun `check mfid skip reasons hide has number flag parsed correctly`() {
        mapOf(
            emptyMap<String, JsonElement>() to false,
            mapOf(ExperimentalProjectConfiguration.MFID_SKIP_REASONS_HIDE_HAS_NUMBER to JsonPrimitive(1)) to false,
            mapOf(ExperimentalProjectConfiguration.MFID_SKIP_REASONS_HIDE_HAS_NUMBER to JsonPrimitive(false)) to false,
            mapOf(ExperimentalProjectConfiguration.MFID_SKIP_REASONS_HIDE_HAS_NUMBER to JsonPrimitive(true)) to true,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).mfidSkipReasonsHideHasNumber).isEqualTo(result)
        }
    }

    @Test
    fun `spoof check mode value parsed correctly`() {
        mapOf(
            emptyMap<String, JsonElement>() to SpoofCheckMode.DISABLED,
            mapOf(ExperimentalProjectConfiguration.SPOOF_CHECK_MODE to JsonPrimitive(null)) to SpoofCheckMode.DISABLED,
            mapOf(ExperimentalProjectConfiguration.SPOOF_CHECK_MODE to JsonPrimitive("string")) to SpoofCheckMode.DISABLED,
            mapOf(ExperimentalProjectConfiguration.SPOOF_CHECK_MODE to JsonPrimitive("ENFORCED")) to SpoofCheckMode.ENFORCED,
            mapOf(ExperimentalProjectConfiguration.SPOOF_CHECK_MODE to JsonPrimitive("RECORDED")) to SpoofCheckMode.RECORDED,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).spoofCheckMode).isEqualTo(result)
        }
    }

    @Test
    fun `spoof check threshold value parsed correctly`() {
        mapOf(
            emptyMap<String, JsonElement>() to 0.33f,
            mapOf(ExperimentalProjectConfiguration.SPOOF_CHECK_THRESHOLD to JsonPrimitive(null)) to 0.33f,
            mapOf(ExperimentalProjectConfiguration.SPOOF_CHECK_THRESHOLD to JsonPrimitive("string")) to 0.33f,
            mapOf(ExperimentalProjectConfiguration.SPOOF_CHECK_THRESHOLD to JsonPrimitive(1)) to 1f,
            mapOf(ExperimentalProjectConfiguration.SPOOF_CHECK_THRESHOLD to JsonPrimitive(0f)) to 0f,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).spoofCheckThreshold).isEqualTo(result)
        }
    }

    @Test
    fun `spoof check max attempts value parsed correctly`() {
        mapOf(
            emptyMap<String, JsonElement>() to 2,
            mapOf(ExperimentalProjectConfiguration.SPOOF_CHECK_MAX_ATTEMPTS to JsonPrimitive(null)) to 2,
            mapOf(ExperimentalProjectConfiguration.SPOOF_CHECK_MAX_ATTEMPTS to JsonPrimitive("string")) to 2,
            mapOf(ExperimentalProjectConfiguration.SPOOF_CHECK_MAX_ATTEMPTS to JsonPrimitive(1)) to 1,
            mapOf(ExperimentalProjectConfiguration.SPOOF_CHECK_MAX_ATTEMPTS to JsonPrimitive(0f)) to 2,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).spoofMaxAttempts).isEqualTo(result)
        }
    }

    @Test
    fun `spoof check max bitmap size value parsed correctly`() {
        mapOf(
            emptyMap<String, JsonElement>() to 1500,
            mapOf(ExperimentalProjectConfiguration.SPOOF_CHECK_MAX_BITMAP_SIZE to JsonPrimitive(null)) to 1500,
            mapOf(ExperimentalProjectConfiguration.SPOOF_CHECK_MAX_BITMAP_SIZE to JsonPrimitive("string")) to 1500,
            mapOf(ExperimentalProjectConfiguration.SPOOF_CHECK_MAX_BITMAP_SIZE to JsonPrimitive(100)) to 720,
            mapOf(ExperimentalProjectConfiguration.SPOOF_CHECK_MAX_BITMAP_SIZE to JsonPrimitive(0f)) to 1500,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).spoofMaxBitmapSize).isEqualTo(result)
        }
    }

    @Test
    fun `spoof check spoof ui duration parsed correctly`() {
        mapOf(
            emptyMap<String, JsonElement>() to 2000,
            mapOf(ExperimentalProjectConfiguration.SPOOF_CHECK_MIN_VALIDATION_UI_DURATION_MS to JsonPrimitive(null)) to 2000,
            mapOf(ExperimentalProjectConfiguration.SPOOF_CHECK_MIN_VALIDATION_UI_DURATION_MS to JsonPrimitive("string")) to 2000,
            mapOf(ExperimentalProjectConfiguration.SPOOF_CHECK_MIN_VALIDATION_UI_DURATION_MS to JsonPrimitive(100)) to 100,
            mapOf(ExperimentalProjectConfiguration.SPOOF_CHECK_MIN_VALIDATION_UI_DURATION_MS to JsonPrimitive(0f)) to 2000,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).spoofMinValidationUiDurationMs).isEqualTo(result)
        }
    }

    @Test
    fun `spoof check spoof error ui duration parsed correctly`() {
        mapOf(
            emptyMap<String, JsonElement>() to 2000,
            mapOf(ExperimentalProjectConfiguration.SPOOF_CHECK_MIN_VALIDATION_ERROR_UI_DURATION_MS to JsonPrimitive(null)) to 2000,
            mapOf(ExperimentalProjectConfiguration.SPOOF_CHECK_MIN_VALIDATION_ERROR_UI_DURATION_MS to JsonPrimitive("string")) to 2000,
            mapOf(ExperimentalProjectConfiguration.SPOOF_CHECK_MIN_VALIDATION_ERROR_UI_DURATION_MS to JsonPrimitive(100)) to 100,
            mapOf(ExperimentalProjectConfiguration.SPOOF_CHECK_MIN_VALIDATION_ERROR_UI_DURATION_MS to JsonPrimitive(0f)) to 2000,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).spoofMinValidationErrorUiDurationMs).isEqualTo(result)
        }
    }

    @Test
    fun `use parent consent as default parsed correctly`() {
        mapOf(
            emptyMap<String, JsonElement>() to false,
            mapOf(ExperimentalProjectConfiguration.USE_PARENTAL_CONSENT_AS_DEFAULT to JsonPrimitive(null)) to false,
            mapOf(ExperimentalProjectConfiguration.USE_PARENTAL_CONSENT_AS_DEFAULT to JsonPrimitive("string")) to false,
            mapOf(ExperimentalProjectConfiguration.USE_PARENTAL_CONSENT_AS_DEFAULT to JsonPrimitive(true)) to true,
            mapOf(ExperimentalProjectConfiguration.USE_PARENTAL_CONSENT_AS_DEFAULT to JsonPrimitive(false)) to false,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).useParentalConsentAsDefault).isEqualTo(result)
        }
    }

    @Test
    fun `face capture max yaw parsed correctly`() {
        mapOf(
            emptyMap<String, JsonElement>() to 30f,
            mapOf(ExperimentalProjectConfiguration.FACE_CAPTURE_MAX_YAW_DEGREES to JsonPrimitive(null)) to 30f,
            mapOf(ExperimentalProjectConfiguration.FACE_CAPTURE_MAX_YAW_DEGREES to JsonPrimitive("string")) to 30f,
            mapOf(ExperimentalProjectConfiguration.FACE_CAPTURE_MAX_YAW_DEGREES to JsonPrimitive("NaN")) to 30f,
            mapOf(ExperimentalProjectConfiguration.FACE_CAPTURE_MAX_YAW_DEGREES to JsonPrimitive("Infinity")) to 30f,
            mapOf(ExperimentalProjectConfiguration.FACE_CAPTURE_MAX_YAW_DEGREES to JsonPrimitive(20)) to 20f,
            mapOf(ExperimentalProjectConfiguration.FACE_CAPTURE_MAX_YAW_DEGREES to JsonPrimitive(22.5f)) to 22.5f,
            mapOf(ExperimentalProjectConfiguration.FACE_CAPTURE_MAX_YAW_DEGREES to JsonPrimitive(0)) to 1f,
            mapOf(ExperimentalProjectConfiguration.FACE_CAPTURE_MAX_YAW_DEGREES to JsonPrimitive(120)) to 90f,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).faceCaptureMaxYawDegrees).isEqualTo(result)
        }
    }

    @Test
    fun `face capture max roll parsed correctly`() {
        mapOf(
            emptyMap<String, JsonElement>() to 15f,
            mapOf(ExperimentalProjectConfiguration.FACE_CAPTURE_MAX_ROLL_DEGREES to JsonPrimitive(null)) to 15f,
            mapOf(ExperimentalProjectConfiguration.FACE_CAPTURE_MAX_ROLL_DEGREES to JsonPrimitive("string")) to 15f,
            mapOf(ExperimentalProjectConfiguration.FACE_CAPTURE_MAX_ROLL_DEGREES to JsonPrimitive("NaN")) to 15f,
            mapOf(ExperimentalProjectConfiguration.FACE_CAPTURE_MAX_ROLL_DEGREES to JsonPrimitive("Infinity")) to 15f,
            mapOf(ExperimentalProjectConfiguration.FACE_CAPTURE_MAX_ROLL_DEGREES to JsonPrimitive(10)) to 10f,
            mapOf(ExperimentalProjectConfiguration.FACE_CAPTURE_MAX_ROLL_DEGREES to JsonPrimitive(-5)) to 1f,
            mapOf(ExperimentalProjectConfiguration.FACE_CAPTURE_MAX_ROLL_DEGREES to JsonPrimitive(100)) to 90f,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).faceCaptureMaxRollDegrees).isEqualTo(result)
        }
    }

    @Test
    fun `face capture accepted area range parsed correctly`() {
        val min = ExperimentalProjectConfiguration.FACE_CAPTURE_MIN_AREA
        val max = ExperimentalProjectConfiguration.FACE_CAPTURE_MAX_AREA
        mapOf(
            emptyMap<String, JsonElement>() to 0.2f..0.5f,
            mapOf(min to JsonPrimitive("string"), max to JsonPrimitive(null)) to 0.2f..0.5f,
            mapOf(min to JsonPrimitive("NaN"), max to JsonPrimitive("Infinity")) to 0.2f..0.5f,
            mapOf(min to JsonPrimitive(0.1f)) to 0.1f..0.5f,
            mapOf(max to JsonPrimitive(0.7f)) to 0.2f..0.7f,
            mapOf(min to JsonPrimitive(0.15f), max to JsonPrimitive(0.6f)) to 0.15f..0.6f,
            mapOf(min to JsonPrimitive(-1), max to JsonPrimitive(2)) to 0f..1f,
            // Empty or inverted range falls back to defaults
            mapOf(min to JsonPrimitive(0.6f)) to 0.2f..0.5f,
            mapOf(min to JsonPrimitive(0.4f), max to JsonPrimitive(0.4f)) to 0.2f..0.5f,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).faceCaptureAcceptedAreaRange).isEqualTo(result)
        }
    }

    @Test
    fun `check device status repeat interval parsed correctly`() {
        mapOf(
            emptyMap<String, JsonElement>() to ExperimentalProjectConfiguration.DEVICE_STATUS_REPEAT_INTERVAL_HOURS_DEFAULT,
            mapOf(ExperimentalProjectConfiguration.DEVICE_STATUS_REPEAT_INTERVAL_HOURS to JsonPrimitive(true))
                to ExperimentalProjectConfiguration.DEVICE_STATUS_REPEAT_INTERVAL_HOURS_DEFAULT,
            mapOf(ExperimentalProjectConfiguration.DEVICE_STATUS_REPEAT_INTERVAL_HOURS to JsonPrimitive(24)) to 24L,
            mapOf(ExperimentalProjectConfiguration.DEVICE_STATUS_REPEAT_INTERVAL_HOURS to JsonPrimitive(0)) to 0L,
            mapOf(ExperimentalProjectConfiguration.DEVICE_STATUS_REPEAT_INTERVAL_HOURS to JsonPrimitive(-5)) to 0L,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).deviceStatusRepeatIntervalHours).isEqualTo(result)
        }
    }

    @Test
    fun `face lighting conditions assessment mode parsed correctly`() {
        mapOf(
            emptyMap<String, JsonElement>() to FaceLightingConditionsAssessmentMode.OFF,
            mapOf(ExperimentalProjectConfiguration.FACE_LIGHTING_CONDITIONS_ASSESSMENT_MODE to JsonPrimitive(1)) to
                FaceLightingConditionsAssessmentMode.OFF,
            mapOf(ExperimentalProjectConfiguration.FACE_LIGHTING_CONDITIONS_ASSESSMENT_MODE to JsonPrimitive("unknown")) to
                FaceLightingConditionsAssessmentMode.OFF,
            mapOf(ExperimentalProjectConfiguration.FACE_LIGHTING_CONDITIONS_ASSESSMENT_MODE to JsonPrimitive("log")) to
                FaceLightingConditionsAssessmentMode.LOG,
            mapOf(ExperimentalProjectConfiguration.FACE_LIGHTING_CONDITIONS_ASSESSMENT_MODE to JsonPrimitive("HINT")) to
                FaceLightingConditionsAssessmentMode.HINT,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).faceLightingConditionsAssessmentMode).isEqualTo(result)
        }
    }

    @Test
    fun `face lighting conditions assessment low brightness parsed correctly`() {
        val key = ExperimentalProjectConfiguration.FACE_LIGHTING_CONDITIONS_ASSESSMENT_LOW_BRIGHTNESS
        mapOf(
            emptyMap<String, JsonElement>() to 18,
            mapOf(key to JsonPrimitive(true)) to 18,
            mapOf(key to JsonPrimitive(-1)) to 0,
            mapOf(key to JsonPrimitive(51)) to 50,
            mapOf(key to JsonPrimitive(20)) to 20,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).faceLightingConditionsAssessmentLowBrightness).isEqualTo(result)
        }
    }

    @Test
    fun `face lighting conditions assessment low contrast parsed correctly`() {
        val key = ExperimentalProjectConfiguration.FACE_LIGHTING_CONDITIONS_ASSESSMENT_LOW_CONTRAST
        mapOf(
            emptyMap<String, JsonElement>() to 100,
            mapOf(key to JsonPrimitive(true)) to 100,
            mapOf(key to JsonPrimitive(-1)) to 0,
            mapOf(key to JsonPrimitive(101)) to 100,
            mapOf(key to JsonPrimitive(30)) to 30,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).faceLightingConditionsAssessmentLowContrast).isEqualTo(result)
        }
    }

    @Test
    fun `face lighting conditions assessment hint debounce parsed correctly`() {
        val key = ExperimentalProjectConfiguration.FACE_LIGHTING_CONDITIONS_ASSESSMENT_HINT_DEBOUNCE_MILLIS
        mapOf(
            emptyMap<String, JsonElement>() to 500L,
            mapOf(key to JsonPrimitive("string")) to 500L,
            mapOf(key to JsonPrimitive(-1)) to 0L,
            mapOf(key to JsonPrimitive(10_000)) to 5_000L,
            mapOf(key to JsonPrimitive(800)) to 800L,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).faceLightingConditionsAssessmentHintDebounceMillis).isEqualTo(result)
        }
    }

    @Test
    fun `face lighting conditions assessment interval parsed correctly`() {
        val key = ExperimentalProjectConfiguration.FACE_LIGHTING_CONDITIONS_ASSESSMENT_INTERVAL_MILLIS
        mapOf(
            emptyMap<String, JsonElement>() to 250L,
            mapOf(key to JsonPrimitive("string")) to 250L,
            mapOf(key to JsonPrimitive(-1)) to 0L,
            mapOf(key to JsonPrimitive(10_000)) to 5_000L,
            mapOf(key to JsonPrimitive(100)) to 100L,
        ).forEach { (config, result) ->
            assertThat(ExperimentalProjectConfiguration(config).faceLightingConditionsAssessmentIntervalMillis).isEqualTo(result)
        }
    }

    @Test
    fun `face auto capture quality relaxation parsed correctly`() {
        val key = ExperimentalProjectConfiguration.FACE_AUTO_CAPTURE_QUALITY_RELAXATION
        val value = Json.parseToJsonElement("""{"mode": "ON", "steps": [{"afterMs": 4000, "threshold": 0.4}], "minFrames": 10}""")

        assertThat(ExperimentalProjectConfiguration(null).faceAutoCaptureQualityRelaxation(0.5f))
            .isEqualTo(FaceAutoCaptureQualityRelaxation.ParseResult.Off)
        assertThat(ExperimentalProjectConfiguration(emptyMap()).faceAutoCaptureQualityRelaxation(0.5f))
            .isEqualTo(FaceAutoCaptureQualityRelaxation.ParseResult.Off)
        assertThat(ExperimentalProjectConfiguration(mapOf(key to JsonPrimitive(true))).faceAutoCaptureQualityRelaxation(0.5f))
            .isInstanceOf(FaceAutoCaptureQualityRelaxation.ParseResult.Invalid::class.java)
        assertThat(ExperimentalProjectConfiguration(mapOf(key to value)).faceAutoCaptureQualityRelaxation(0.5f)).isEqualTo(
            FaceAutoCaptureQualityRelaxation.ParseResult.Valid(
                FaceAutoCaptureQualityRelaxation(
                    mode = FaceAutoCaptureQualityRelaxation.Mode.ON,
                    steps = listOf(FaceAutoCaptureQualityRelaxation.Step(4000L, 0.4f)),
                    minFrames = 10,
                ),
            ),
        )
        // Every step must be below the configured threshold passed in
        assertThat(ExperimentalProjectConfiguration(mapOf(key to value)).faceAutoCaptureQualityRelaxation(0.4f))
            .isInstanceOf(FaceAutoCaptureQualityRelaxation.ParseResult.Invalid::class.java)
    }
}
