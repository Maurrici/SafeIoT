package com.ahriados.safeiot.services.api

import com.ahriados.safeiot.data.ObserverResponse
import com.ahriados.safeiot.data.UserSearchResponse
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface PatientObserverService {
    @GET("/observers/search")
    suspend fun searchUser(
        @Query("email") email: String,
        @Query("target_type") targetType: String
    ): Response<UserSearchResponse>

    @POST("/observers/{observer_id}/patients/{patient_id}")
    suspend fun linkUsers(
        @Path("observer_id") observerId: String,
        @Path("patient_id") patientId: String
    ): Response<ObserverResponse>
}