package com.ahriados.safeiot.data

data class FallEventUI(
    val registerId: String,
    val patientId: String,
    val patientName: String,
    val date: String,
    val isFallConfirmed: Boolean
)