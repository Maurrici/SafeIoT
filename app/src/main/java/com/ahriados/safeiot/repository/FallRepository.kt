package com.ahriados.safeiot.repository

import android.util.Log
import com.ahriados.safeiot.models.FallRegisterResponse
import com.ahriados.safeiot.services.api.FallService
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

class FallRepository(
    private val fallService: FallService
) {
    private val TAG = "FallRepository"

    suspend fun getFallEvents(
        userId: String,
        profileType: String,
        associatedPatientIds: List<String>
    ): List<FallRegisterResponse> {

        val rawFalls = when (profileType) {
            "PACIENTE" -> {
                Log.d(TAG, "Buscando quedas para o próprio paciente: $userId")
                fallService.getFallsByPatientId(userId)
            }
            "OBSERVADOR" -> {
                Log.d(TAG, "Buscando quedas para ${associatedPatientIds.size} pacientes em paralelo.")
                getFallsForMultiplePatients(associatedPatientIds)
            }
            else -> emptyList()
        }

        return rawFalls
    }

    private suspend fun getFallsForMultiplePatients(patientIds: List<String>): List<FallRegisterResponse> = coroutineScope {
        if (patientIds.isEmpty()) return@coroutineScope emptyList()

        val deferredResults = patientIds.map { id ->
            async {
                try {
                    fallService.getFallsByPatientId(id)
                } catch (e: Exception) {
                    Log.e(TAG, "Falha ao buscar quedas para o paciente $id", e)
                    emptyList()
                }
            }
        }
        deferredResults.awaitAll().flatten()
    }
}