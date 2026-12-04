package com.simprints.face.capture

import androidx.annotation.Keep
import com.simprints.core.domain.common.FlowType
import com.simprints.core.domain.step.StepParams
import com.simprints.infra.config.store.models.ModalitySdkType
import kotlinx.serialization.Serializable

@Keep
@Serializable
data class FaceCaptureParams(
    val samplesToCapture: Int,
    val faceSDK: ModalitySdkType,
    /** Null only for a step cached by an app version that did not record the flow. */
    val flowType: FlowType? = null,
) : StepParams
