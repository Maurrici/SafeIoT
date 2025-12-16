package com.ahriados.safeiot.services.api

import com.ahriados.safeiot.models.FallRegisterResponse
import retrofit2.http.GET
import retrofit2.http.Query

interface FallService {
    @GET("/fall-registers/")
    suspend fun getFallsByPatientId(@Query("patient_id") patientId: String): List<FallRegisterResponse>
}