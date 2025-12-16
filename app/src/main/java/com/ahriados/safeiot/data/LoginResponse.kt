package com.ahriados.safeiot.data

import android.os.Parcelable
import com.google.gson.annotations.SerializedName
import kotlinx.android.parcel.Parcelize

@Parcelize
data class PatientResponse(
    @SerializedName("_id")
    val id: String,
    val name: String,
    val email: String,
    @SerializedName("phoneNumber")
    val phoneNumber: String?,
    @SerializedName("observer_ids")
    val observerIds: List<String> = emptyList()
): Parcelable

data class ObserverResponse(
    @SerializedName("_id")
    val id: String,
    val name: String,
    val email: String,
    @SerializedName("phoneNumber")
    val phoneNumber: String?,
    @SerializedName("patient_ids")
    val patientIds: List<String> = emptyList()
)