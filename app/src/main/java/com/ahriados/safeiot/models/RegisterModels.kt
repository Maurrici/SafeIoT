package com.ahriados.safeiot.models

import com.google.gson.annotations.SerializedName

data class UserRegisterRequest(
    val name: String,
    val email: String,
    val password: String,
    val phoneNumber: String? = null
)

data class PatientResponse(
    @SerializedName("_id") val id: String,
    val name: String,
    val email: String,
    val phoneNumber: String?,
    val observer_ids: List<String> = emptyList()
)

data class ObserverResponse(
    @SerializedName("_id") val id: String,
    val name: String,
    val email: String,
    val phoneNumber: String?,
    val patient_ids: List<String> = emptyList()
)