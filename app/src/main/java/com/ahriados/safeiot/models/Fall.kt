package com.ahriados.safeiot.models

import android.os.Parcelable
import com.ahriados.safeiot.data.PatientResponse
import com.google.gson.annotations.SerializedName
import kotlinx.android.parcel.Parcelize

@Parcelize
data class FallDataResponse(
    val ax: Float,
    val ay: Float,
    val az: Float,
    val gx: Float,
    val gy: Float,
    val gz: Float
): Parcelable

@Parcelize
data class FallRegisterResponse(
    @SerializedName("_id")
    val id: String,
    @SerializedName("patient")
    val patient: PatientResponse,
    val date: String,
    @SerializedName("is_fall")
    val isFall: Boolean,
    @SerializedName("data_points")
    val dataPoints: List<FallDataResponse>
): Parcelable