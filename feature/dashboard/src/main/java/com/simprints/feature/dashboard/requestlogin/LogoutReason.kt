package com.simprints.feature.dashboard.requestlogin

import android.os.Parcelable
import androidx.annotation.Keep
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable

// Parcelable for the XML navigation arguments, Serializable for the Navigation 3 `RequestLoginKey`.
@Keep
@Parcelize
@Serializable
data class LogoutReason(
    val title: String,
    val body: String,
) : Parcelable
