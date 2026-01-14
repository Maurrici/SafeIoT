package com.ahriados.safeiot.services.api

import com.ahriados.safeiot.data.LoginRequest
import com.ahriados.safeiot.data.ObserverResponse
import com.ahriados.safeiot.data.PatientResponse
import com.ahriados.safeiot.models.UserRegisterRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface AuthService {
    @POST("patients/login")
    suspend fun loginPatient(@Body request: LoginRequest): PatientResponse

    @POST("/observers/login")
    suspend fun loginObserver(@Body request: LoginRequest): ObserverResponse

    @POST("patients/")
    suspend fun createPatient(@Body request: UserRegisterRequest): Response<PatientResponse>

    @POST("observers/")
    suspend fun createObserver(@Body request: UserRegisterRequest): Response<ObserverResponse>
}