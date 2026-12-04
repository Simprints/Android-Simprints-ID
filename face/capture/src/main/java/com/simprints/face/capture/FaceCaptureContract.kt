package com.simprints.face.capture

import com.simprints.core.domain.common.FlowType
import com.simprints.infra.config.store.models.ModalitySdkType

object FaceCaptureContract {
    val DESTINATION = R.id.faceCaptureControllerFragment

    fun getParams(
        flowType: FlowType,
        samplesToCapture: Int,
        faceSDK: ModalitySdkType,
    ) = FaceCaptureParams(samplesToCapture, faceSDK, flowType)
}
