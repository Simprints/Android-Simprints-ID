package com.simprints.infra.config.store.models

import com.simprints.infra.config.store.models.FaceConfiguration.SpoofCheckMode
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * Thin wrapper around custom project configuration to keep all the experimental
 * feature definitions in a single place and make calls explicit and type-safe.
 */
data class ExperimentalProjectConfiguration(
    private val customConfig: Map<String, JsonElement>?,
) {
    val disableSubjectPoolValidation: Boolean
        get() = customConfig
            ?.get(DISABLE_SUBJECT_POOL_VALIDATION)
            ?.jsonPrimitive
            ?.booleanOrNull
            .let { it == true }

    val faceAutoCaptureImagingDurationMillis: Long
        get() = customConfig
            ?.get(FACE_AUTO_CAPTURE_IMAGING_DURATION_MILLIS)
            ?.jsonPrimitive
            ?.longOrNull
            ?.coerceIn(FACE_AUTO_CAPTURE_IMAGING_DURATION_MILLIS_MIN, FACE_AUTO_CAPTURE_IMAGING_DURATION_MILLIS_MAX)
            ?: FACE_AUTO_CAPTURE_IMAGING_DURATION_MILLIS_DEFAULT

    /**
     * Staged relaxation of the face auto-capture quality threshold. Off unless a valid value is set.
     *
     * @param qualityThreshold configured quality threshold of the project's face SDK, which every step must be below
     */
    fun faceAutoCaptureQualityRelaxation(qualityThreshold: Float): FaceAutoCaptureQualityRelaxation.ParseResult =
        FaceAutoCaptureQualityRelaxation.parse(customConfig?.get(FACE_AUTO_CAPTURE_QUALITY_RELAXATION), qualityThreshold)

    /**
     * Maximum absolute face yaw (in degrees) accepted during face capture. Applies to all face SDKs.
     */
    val faceCaptureMaxYawDegrees: Float
        get() = customConfig
            ?.get(FACE_CAPTURE_MAX_YAW_DEGREES)
            ?.jsonPrimitive
            ?.floatOrNull
            ?.takeIf { it.isFinite() }
            ?.coerceIn(FACE_CAPTURE_MAX_ANGLE_DEGREES_MIN, FACE_CAPTURE_MAX_ANGLE_DEGREES_MAX)
            ?: FACE_CAPTURE_MAX_YAW_DEGREES_DEFAULT

    /**
     * Maximum absolute face roll (in degrees) accepted during face capture. Applies to all face SDKs.
     */
    val faceCaptureMaxRollDegrees: Float
        get() = customConfig
            ?.get(FACE_CAPTURE_MAX_ROLL_DEGREES)
            ?.jsonPrimitive
            ?.floatOrNull
            ?.takeIf { it.isFinite() }
            ?.coerceIn(FACE_CAPTURE_MAX_ANGLE_DEGREES_MIN, FACE_CAPTURE_MAX_ANGLE_DEGREES_MAX)
            ?: FACE_CAPTURE_MAX_ROLL_DEGREES_DEFAULT

    /**
     * Range of the relative frame area the face bounding box must occupy during face capture.
     * Applies to all face SDKs. Falls back to the default range if the configured range is empty.
     */
    val faceCaptureAcceptedAreaRange: ClosedFloatingPointRange<Float>
        get() {
            val min = customConfig
                ?.get(FACE_CAPTURE_MIN_AREA)
                ?.jsonPrimitive
                ?.floatOrNull
                ?.takeIf { it.isFinite() }
                ?.coerceIn(0f, 1f)
                ?: FACE_CAPTURE_MIN_AREA_DEFAULT
            val max = customConfig
                ?.get(FACE_CAPTURE_MAX_AREA)
                ?.jsonPrimitive
                ?.floatOrNull
                ?.takeIf { it.isFinite() }
                ?.coerceIn(0f, 1f)
                ?: FACE_CAPTURE_MAX_AREA_DEFAULT
            return if (min < max) min..max else FACE_CAPTURE_MIN_AREA_DEFAULT..FACE_CAPTURE_MAX_AREA_DEFAULT
        }

    val recordsDbMigrationFromRealmEnabled: Boolean
        get() = customConfig
            ?.get(RECORDS_DB_MIGRATION_FROM_REALM_TO_ROOM_ENABLED)
            ?.jsonPrimitive
            ?.booleanOrNull
            .let { it == true }

    val recordsDbMigrationFromRealmMaxRetries: Int
        get() = customConfig
            ?.get(RECORDS_DB_MIGRATION_FROM_REALM_TO_ROOM_MAX_RETRIES)
            ?.jsonPrimitive
            ?.intOrNull
            ?: RECORDS_DB_MIGRATION_FROM_REALM_TO_ROOM_DEFAULT_MAX_RETRIES

    val fallbackToCommCareThresholdDays: Long
        get() = customConfig
            ?.get(FALLBACK_TO_COMMCARE_THRESHOLD_DAYS)
            ?.jsonPrimitive
            ?.longOrNull
            ?: FALLBACK_TO_COMMCARE_THRESHOLD_DAYS_DEFAULT

    val ocrUseHighRes: Boolean
        get() = customConfig
            ?.get(OCR_USE_HIGH_RES)
            ?.jsonPrimitive
            ?.booleanOrNull
            ?: OCR_USE_HIGH_RES_DEFAULT

    val ocrKeepHighResDetail: Boolean
        get() = customConfig
            ?.get(OCR_KEEP_HIGH_RES_DETAIL)
            ?.jsonPrimitive
            ?.booleanOrNull
            ?: OCR_KEEP_HIGH_RES_DETAIL_DEFAULT

    val ocrCaptures: Int
        get() = customConfig
            ?.get(OCR_CAPTURES)
            ?.jsonPrimitive
            ?.intOrNull
            ?: OCR_CAPTURES_DEFAULT

    val ocrReadFaydaBarcode: Boolean
        get() = customConfig
            ?.get(OCR_READ_FAYDA_BARCODE)
            ?.jsonPrimitive
            ?.booleanOrNull
            ?: OCR_READ_FAYDA_BARCODE_DEFAULT

    val allowConfirmingGuidsNotInCallback: Boolean
        get() = customConfig
            ?.get(ALLOW_CONFIRMING_GUIDS_NOT_IN_CALLBACK)
            ?.jsonPrimitive
            ?.booleanOrNull
            .let { it == true }

    val mfidLightingConditionsAssessmentEnabled: Boolean
        get() = customConfig
            ?.get(MFID_LIGHTING_CONDITIONS_ASSESSMENT_ENABLED)
            ?.jsonPrimitive
            ?.booleanOrNull
            .let { it == true }

    val mfidLightingConditionsAssessmentPadding: Int
        get() = customConfig
            ?.get(MFID_LIGHTING_CONDITIONS_ASSESSMENT_PADDING)
            ?.jsonPrimitive
            ?.intOrNull
            ?.coerceIn(
                MFID_LIGHTING_CONDITIONS_ASSESSMENT_PADDING_MIN,
                MFID_LIGHTING_CONDITIONS_ASSESSMENT_PADDING_MAX,
            )
            ?: MFID_LIGHTING_CONDITIONS_ASSESSMENT_PADDING_DEFAULT

    val mfidLightingConditionsAssessmentLowContrast: Int
        get() = customConfig
            ?.get(MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_CONTRAST)
            ?.jsonPrimitive
            ?.intOrNull
            ?.coerceIn(
                MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_CONTRAST_MIN,
                MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_CONTRAST_MAX,
            )
            ?: MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_CONTRAST_DEFAULT

    val mfidLightingConditionsAssessmentLowBrightness: Int
        get() = customConfig
            ?.get(MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_BRIGHTNESS)
            ?.jsonPrimitive
            ?.intOrNull
            ?.coerceIn(
                MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_BRIGHTNESS_MIN,
                MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_BRIGHTNESS_MAX,
            )
            ?: MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_BRIGHTNESS_DEFAULT

    val mfidLightingConditionsAssessmentHighBrightness: Int
        get() = customConfig
            ?.get(MFID_LIGHTING_CONDITIONS_ASSESSMENT_HIGH_BRIGHTNESS)
            ?.jsonPrimitive
            ?.intOrNull
            ?.coerceIn(
                MFID_LIGHTING_CONDITIONS_ASSESSMENT_HIGH_BRIGHTNESS_MIN,
                MFID_LIGHTING_CONDITIONS_ASSESSMENT_HIGH_BRIGHTNESS_MAX,
            )
            ?: MFID_LIGHTING_CONDITIONS_ASSESSMENT_HIGH_BRIGHTNESS_DEFAULT

    val mfidLightingConditionsAssessmentGlareBrightness: Int
        get() = customConfig
            ?.get(MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_BRIGHTNESS)
            ?.jsonPrimitive
            ?.intOrNull
            ?.coerceIn(
                MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_BRIGHTNESS_MIN,
                MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_BRIGHTNESS_MAX,
            )
            ?: MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_BRIGHTNESS_DEFAULT

    val mfidLightingConditionsAssessmentGlareSensitivity: Int
        get() = customConfig
            ?.get(MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_SENSITIVITY)
            ?.jsonPrimitive
            ?.intOrNull
            ?.coerceIn(
                MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_SENSITIVITY_MIN,
                MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_SENSITIVITY_MAX,
            )
            ?: MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_SENSITIVITY_DEFAULT

    /** Lighting check during face capture: off, log only (telemetry) or hint (telemetry plus too-dark hint). */
    val faceLightingConditionsAssessmentMode: FaceLightingConditionsAssessmentMode
        get() = customConfig
            ?.get(FACE_LIGHTING_CONDITIONS_ASSESSMENT_MODE)
            ?.jsonPrimitive
            ?.contentOrNull
            ?.let { FaceLightingConditionsAssessmentMode.fromString(it) }
            ?: FaceLightingConditionsAssessmentMode.OFF

    /** Median brightness of the face region, in percent of maximum, below which the frame is too dark. */
    val faceLightingConditionsAssessmentLowBrightness: Int
        get() = customConfig
            ?.get(FACE_LIGHTING_CONDITIONS_ASSESSMENT_LOW_BRIGHTNESS)
            ?.jsonPrimitive
            ?.intOrNull
            ?.coerceIn(
                FACE_LIGHTING_CONDITIONS_ASSESSMENT_LOW_BRIGHTNESS_MIN,
                FACE_LIGHTING_CONDITIONS_ASSESSMENT_LOW_BRIGHTNESS_MAX,
            )
            ?: FACE_LIGHTING_CONDITIONS_ASSESSMENT_LOW_BRIGHTNESS_DEFAULT

    /** Contrast (P95 minus P5), in percent of maximum, that a too-dark frame must also be below. 100 disables the contrast condition. */
    val faceLightingConditionsAssessmentLowContrast: Int
        get() = customConfig
            ?.get(FACE_LIGHTING_CONDITIONS_ASSESSMENT_LOW_CONTRAST)
            ?.jsonPrimitive
            ?.intOrNull
            ?.coerceIn(
                FACE_LIGHTING_CONDITIONS_ASSESSMENT_LOW_CONTRAST_MIN,
                FACE_LIGHTING_CONDITIONS_ASSESSMENT_LOW_CONTRAST_MAX,
            )
            ?: FACE_LIGHTING_CONDITIONS_ASSESSMENT_LOW_CONTRAST_DEFAULT

    /** How long the too-dark condition must hold, or stop holding, before the hint is shown or hidden. */
    val faceLightingConditionsAssessmentHintDebounceMillis: Long
        get() = customConfig
            ?.get(FACE_LIGHTING_CONDITIONS_ASSESSMENT_HINT_DEBOUNCE_MILLIS)
            ?.jsonPrimitive
            ?.longOrNull
            ?.coerceIn(
                FACE_LIGHTING_CONDITIONS_ASSESSMENT_HINT_DEBOUNCE_MILLIS_MIN,
                FACE_LIGHTING_CONDITIONS_ASSESSMENT_HINT_DEBOUNCE_MILLIS_MAX,
            )
            ?: FACE_LIGHTING_CONDITIONS_ASSESSMENT_HINT_DEBOUNCE_MILLIS_DEFAULT

    /** Minimum time between two lighting measurements; the last result is reused in between. */
    val faceLightingConditionsAssessmentIntervalMillis: Long
        get() = customConfig
            ?.get(FACE_LIGHTING_CONDITIONS_ASSESSMENT_INTERVAL_MILLIS)
            ?.jsonPrimitive
            ?.longOrNull
            ?.coerceIn(
                FACE_LIGHTING_CONDITIONS_ASSESSMENT_INTERVAL_MILLIS_MIN,
                FACE_LIGHTING_CONDITIONS_ASSESSMENT_INTERVAL_MILLIS_MAX,
            )
            ?: FACE_LIGHTING_CONDITIONS_ASSESSMENT_INTERVAL_MILLIS_DEFAULT

    val minimumFreeSpaceMb: Int
        get() = customConfig
            ?.get(MINIMUM_FREE_SPACE_MB)
            ?.jsonPrimitive
            ?.intOrNull
            ?.coerceAtLeast(0)
            ?: MINIMUM_FREE_SPACE_MB_DEFAULT

    val useBalancedLocationAccuracy: Boolean
        get() = customConfig
            ?.get(USE_BALANCED_LOCATION_ACCURACY)
            ?.jsonPrimitive
            ?.booleanOrNull
            .let { it == true }

    val mfidDefaultSkipReason: String?
        get() = customConfig
            ?.get(MFID_DEFAULT_SKIP_REASON)
            ?.jsonPrimitive
            ?.contentOrNull
            ?.takeIf { it.isNotEmpty() }

    val mfidSkipReasonsHideHasNumber: Boolean
        get() = customConfig
            ?.get(MFID_SKIP_REASONS_HIDE_HAS_NUMBER)
            ?.jsonPrimitive
            ?.booleanOrNull
            .let { it == true }

    // TODO Temporary flags until configuration is added to FaceSdkConfiguration
    val spoofCheckMode: SpoofCheckMode
        get() = customConfig
            ?.get(SPOOF_CHECK_MODE)
            ?.jsonPrimitive
            ?.contentOrNull
            ?.let { SpoofCheckMode.fromString(it) }
            ?: SpoofCheckMode.DISABLED

    // TODO Temporary flags until configuration is added to FaceSdkConfiguration
    val spoofCheckThreshold: Float
        get() = customConfig
            ?.get(SPOOF_CHECK_THRESHOLD)
            ?.jsonPrimitive
            ?.floatOrNull
            ?.coerceIn(0f, 1f)
            ?: SPOOF_CHECK_THRESHOLD_DEFAULT

    // TODO Temporary flags until configuration is added to FaceSdkConfiguration
    val spoofMaxAttempts: Int
        get() = customConfig
            ?.get(SPOOF_CHECK_MAX_ATTEMPTS)
            ?.jsonPrimitive
            ?.intOrNull
            ?.coerceAtLeast(1)
            ?: SPOOF_CHECK_MAX_ATTEMPTS_DEFAULT

    // TODO Temporary flags until configuration is added to FaceSdkConfiguration
    val spoofMaxBitmapSize: Int
        get() = customConfig
            ?.get(SPOOF_CHECK_MAX_BITMAP_SIZE)
            ?.jsonPrimitive
            ?.intOrNull
            ?.coerceAtLeast(SPOOF_CHECK_MAX_BITMAP_SIZE_MINIMUM)
            ?: SPOOF_CHECK_MAX_BITMAP_SIZE_DEFAULT

    // TODO Temporary flags until configuration is added to FaceSdkConfiguration
    val spoofMinValidationUiDurationMs: Int
        get() = customConfig
            ?.get(SPOOF_CHECK_MIN_VALIDATION_UI_DURATION_MS)
            ?.jsonPrimitive
            ?.intOrNull
            ?.coerceAtLeast(0)
            ?: SPOOF_CHECK_MIN_VALIDATION_UI_DURATION_MS_DEFAULT

    // TODO Temporary flags until configuration is added to FaceSdkConfiguration
    val spoofMinValidationErrorUiDurationMs: Int
        get() = customConfig
            ?.get(SPOOF_CHECK_MIN_VALIDATION_ERROR_UI_DURATION_MS)
            ?.jsonPrimitive
            ?.intOrNull
            ?.coerceAtLeast(0)
            ?: SPOOF_CHECK_MIN_VALIDATION_ERROR_UI_DURATION_MS_DEFAULT

    val useParentalConsentAsDefault: Boolean
        get() = customConfig
            ?.get(USE_PARENTAL_CONSENT_AS_DEFAULT)
            ?.jsonPrimitive
            ?.booleanOrNull
            .let { it == true }

    /** How often the device data state is reported to the backend, `0` disables the reporting. */
    val deviceStatusRepeatIntervalHours: Long
        get() = customConfig
            ?.get(DEVICE_STATUS_REPEAT_INTERVAL_HOURS)
            ?.jsonPrimitive
            ?.longOrNull
            ?.coerceAtLeast(0)
            ?: DEVICE_STATUS_REPEAT_INTERVAL_HOURS_DEFAULT

    companion object {
        internal const val DISABLE_SUBJECT_POOL_VALIDATION = "disableSubjectPoolValidation"
        internal const val FACE_AUTO_CAPTURE_IMAGING_DURATION_MILLIS = "faceAutoCaptureImagingDurationMillis"

        internal const val RECORDS_DB_MIGRATION_FROM_REALM_TO_ROOM_ENABLED = "recordsDbMigrationFromRealmEnabled"
        const val RECORDS_DB_MIGRATION_FROM_REALM_TO_ROOM_MAX_RETRIES = "recordsDbMigrationFromRealmMaxRetries"
        internal const val RECORDS_DB_MIGRATION_FROM_REALM_TO_ROOM_DEFAULT_MAX_RETRIES = 10
        internal const val FACE_AUTO_CAPTURE_IMAGING_DURATION_MILLIS_MIN = 1L
        const val FACE_AUTO_CAPTURE_IMAGING_DURATION_MILLIS_DEFAULT = 3_000L
        internal const val FACE_AUTO_CAPTURE_IMAGING_DURATION_MILLIS_MAX = 60_000L

        const val FACE_AUTO_CAPTURE_QUALITY_RELAXATION = "faceAutoCaptureQualityRelaxation"

        const val FACE_CAPTURE_MAX_YAW_DEGREES = "faceCaptureMaxYawDegrees"
        const val FACE_CAPTURE_MAX_YAW_DEGREES_DEFAULT = 30f
        const val FACE_CAPTURE_MAX_ROLL_DEGREES = "faceCaptureMaxRollDegrees"
        const val FACE_CAPTURE_MAX_ROLL_DEGREES_DEFAULT = 15f
        internal const val FACE_CAPTURE_MAX_ANGLE_DEGREES_MIN = 1f
        internal const val FACE_CAPTURE_MAX_ANGLE_DEGREES_MAX = 90f
        const val FACE_CAPTURE_MIN_AREA = "faceCaptureMinArea"
        const val FACE_CAPTURE_MIN_AREA_DEFAULT = 0.2f
        const val FACE_CAPTURE_MAX_AREA = "faceCaptureMaxArea"
        const val FACE_CAPTURE_MAX_AREA_DEFAULT = 0.5f

        internal const val FALLBACK_TO_COMMCARE_THRESHOLD_DAYS = "fallbackToCommCareThresholdDays"
        internal const val FALLBACK_TO_COMMCARE_THRESHOLD_DAYS_DEFAULT = 5L

        internal const val OCR_USE_HIGH_RES = "ocrHighRes"
        internal const val OCR_USE_HIGH_RES_DEFAULT = true
        internal const val OCR_KEEP_HIGH_RES_DETAIL = "ocrKeepHighResDetail"
        internal const val OCR_KEEP_HIGH_RES_DETAIL_DEFAULT = true
        internal const val OCR_CAPTURES = "ocrCaptures"
        internal const val OCR_CAPTURES_DEFAULT = 3
        const val OCR_READ_FAYDA_BARCODE = "ocrReadFaydaBarcode"
        internal const val OCR_READ_FAYDA_BARCODE_DEFAULT = false

        const val ALLOW_CONFIRMING_GUIDS_NOT_IN_CALLBACK = "allowConfirmingGuidsNotInCallback"

        const val MFID_LIGHTING_CONDITIONS_ASSESSMENT_ENABLED = "mfidLightingConditionsAssessmentEnabled"

        const val MFID_LIGHTING_CONDITIONS_ASSESSMENT_PADDING = "mfidLightingConditionsAssessmentPadding"
        internal const val MFID_LIGHTING_CONDITIONS_ASSESSMENT_PADDING_DEFAULT = 5
        internal const val MFID_LIGHTING_CONDITIONS_ASSESSMENT_PADDING_MIN = 0
        internal const val MFID_LIGHTING_CONDITIONS_ASSESSMENT_PADDING_MAX = 30

        const val MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_CONTRAST = "mfidLightingConditionsAssessmentLowContrast"
        internal const val MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_CONTRAST_DEFAULT = 30
        internal const val MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_CONTRAST_MIN = 0
        internal const val MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_CONTRAST_MAX = 50

        const val MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_BRIGHTNESS = "mfidLightingConditionsAssessmentLowBrightness"
        internal const val MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_BRIGHTNESS_DEFAULT = 25
        internal const val MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_BRIGHTNESS_MIN = 0
        internal const val MFID_LIGHTING_CONDITIONS_ASSESSMENT_LOW_BRIGHTNESS_MAX = 50

        const val MFID_LIGHTING_CONDITIONS_ASSESSMENT_HIGH_BRIGHTNESS = "mfidLightingConditionsAssessmentHighBrightness"
        internal const val MFID_LIGHTING_CONDITIONS_ASSESSMENT_HIGH_BRIGHTNESS_DEFAULT = 95
        internal const val MFID_LIGHTING_CONDITIONS_ASSESSMENT_HIGH_BRIGHTNESS_MIN = 50
        internal const val MFID_LIGHTING_CONDITIONS_ASSESSMENT_HIGH_BRIGHTNESS_MAX = 100

        const val MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_BRIGHTNESS = "mfidLightingConditionsAssessmentGlareBrightness"
        internal const val MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_BRIGHTNESS_DEFAULT = 99
        internal const val MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_BRIGHTNESS_MIN = 50
        internal const val MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_BRIGHTNESS_MAX = 100

        const val MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_SENSITIVITY = "mfidLightingConditionsAssessmentGlareSensitivity"
        internal const val MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_SENSITIVITY_DEFAULT = 6
        internal const val MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_SENSITIVITY_MIN = 1
        internal const val MFID_LIGHTING_CONDITIONS_ASSESSMENT_GLARE_SENSITIVITY_MAX = 20

        const val FACE_LIGHTING_CONDITIONS_ASSESSMENT_MODE = "faceLightingConditionsAssessmentMode"

        const val FACE_LIGHTING_CONDITIONS_ASSESSMENT_LOW_BRIGHTNESS = "faceLightingConditionsAssessmentLowBrightness"
        const val FACE_LIGHTING_CONDITIONS_ASSESSMENT_LOW_BRIGHTNESS_DEFAULT = 18 // about 45 of 255: GG2 matching accuracy drops below this
        internal const val FACE_LIGHTING_CONDITIONS_ASSESSMENT_LOW_BRIGHTNESS_MIN = 0
        internal const val FACE_LIGHTING_CONDITIONS_ASSESSMENT_LOW_BRIGHTNESS_MAX = 50

        const val FACE_LIGHTING_CONDITIONS_ASSESSMENT_LOW_CONTRAST = "faceLightingConditionsAssessmentLowContrast"
        const val FACE_LIGHTING_CONDITIONS_ASSESSMENT_LOW_CONTRAST_DEFAULT = 100
        internal const val FACE_LIGHTING_CONDITIONS_ASSESSMENT_LOW_CONTRAST_MIN = 0
        internal const val FACE_LIGHTING_CONDITIONS_ASSESSMENT_LOW_CONTRAST_MAX = 100

        const val FACE_LIGHTING_CONDITIONS_ASSESSMENT_HINT_DEBOUNCE_MILLIS = "faceLightingConditionsAssessmentHintDebounceMillis"
        const val FACE_LIGHTING_CONDITIONS_ASSESSMENT_HINT_DEBOUNCE_MILLIS_DEFAULT = 500L
        internal const val FACE_LIGHTING_CONDITIONS_ASSESSMENT_HINT_DEBOUNCE_MILLIS_MIN = 0L
        internal const val FACE_LIGHTING_CONDITIONS_ASSESSMENT_HINT_DEBOUNCE_MILLIS_MAX = 5_000L

        const val FACE_LIGHTING_CONDITIONS_ASSESSMENT_INTERVAL_MILLIS = "faceLightingConditionsAssessmentIntervalMillis"
        const val FACE_LIGHTING_CONDITIONS_ASSESSMENT_INTERVAL_MILLIS_DEFAULT = 250L
        internal const val FACE_LIGHTING_CONDITIONS_ASSESSMENT_INTERVAL_MILLIS_MIN = 0L
        internal const val FACE_LIGHTING_CONDITIONS_ASSESSMENT_INTERVAL_MILLIS_MAX = 5_000L

        const val MINIMUM_FREE_SPACE_MB = "minimumFreeSpaceMb"
        const val MINIMUM_FREE_SPACE_MB_DEFAULT = 1024 // 1GB

        const val USE_BALANCED_LOCATION_ACCURACY = "useBalancedLocationAccuracy"

        const val MFID_DEFAULT_SKIP_REASON = "mfidDefaultSkipReason"
        const val MFID_SKIP_REASONS_HIDE_HAS_NUMBER = "mfidSkipReasonsHideHasNumber"

        const val SPOOF_CHECK_MODE = "spoofCheckMode"
        const val SPOOF_CHECK_THRESHOLD = "spoofCheckThreshold"

        const val SPOOF_CHECK_THRESHOLD_DEFAULT = 0.33f

        const val SPOOF_CHECK_MAX_ATTEMPTS = "spoofMaxAttempts"
        const val SPOOF_CHECK_MAX_ATTEMPTS_DEFAULT = 2

        const val SPOOF_CHECK_MAX_BITMAP_SIZE = "spoofMaxBitmapSize"
        const val SPOOF_CHECK_MAX_BITMAP_SIZE_MINIMUM = 720
        const val SPOOF_CHECK_MAX_BITMAP_SIZE_DEFAULT = 1500

        const val SPOOF_CHECK_MIN_VALIDATION_UI_DURATION_MS = "spoofMinValidationUiDurationMs"
        const val SPOOF_CHECK_MIN_VALIDATION_UI_DURATION_MS_DEFAULT = 2000
        const val SPOOF_CHECK_MIN_VALIDATION_ERROR_UI_DURATION_MS = "spoofMinValidationErrorUiDurationMs"
        const val SPOOF_CHECK_MIN_VALIDATION_ERROR_UI_DURATION_MS_DEFAULT = 2000

        const val USE_PARENTAL_CONSENT_AS_DEFAULT = "useParentalConsentAsDefault"

        const val DEVICE_STATUS_REPEAT_INTERVAL_HOURS = "deviceStatusRepeatIntervalHours"
        const val DEVICE_STATUS_REPEAT_INTERVAL_HOURS_DEFAULT = 8L
    }
}
