package com.ahriados.safeiot.util

import android.content.Context
import android.os.Environment
import android.util.Log
import java.io.File
import java.io.FileWriter
import java.io.IOException

object CsvDataUtil {
    private const val TAG = "CsvDataUtil"
    private const val SUB_DIR = "SafeIoTLogs"
    private lateinit var csvFile: File
    private const val CSV_HEADER = "Timestamp,ax,ay,az,gx,gy,gz\n"

    fun createNewLogFile(context: Context, fileNumber: Number) {
        try {
            @Suppress("DEPRECATION")
            val downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)

            val logDir = File(downloadDir, SUB_DIR)
            if (!logDir.exists()) {
                logDir.mkdirs()
            }

            val format = "dd_MM_yyyy"

            val timestamp = android.text.format.DateFormat.format(format, System.currentTimeMillis())

            val fileName = "IMU_LOG_${timestamp}_${fileNumber}.csv"
            csvFile = File(logDir, fileName)

            FileWriter(csvFile, true).use { writer ->
                writer.append(CSV_HEADER)
                Log.i(TAG, "Novo arquivo CSV criado PUBLICAMENTE: ${csvFile.absolutePath}")
            }

        } catch (e: IOException) {
            Log.e(TAG, "Erro ao criar arquivo ou diretório CSV", e)
        } catch (e: SecurityException) {
            Log.e(TAG, "Erro de permissão ao acessar armazenamento externo", e)
        }
    }

    fun appendData(timestamp: String, payloadJson: String) {
        if (!::csvFile.isInitialized) {
            Log.w(TAG, "Arquivo CSV não inicializado. Chame createNewLogFile primeiro.")
            return
        }

        val data = parseJsonToCsvLine(payloadJson)

        val csvLine = "$timestamp,$data\n"

        try {
            FileWriter(csvFile, true).use { writer ->
                writer.append(csvLine)
            }
        } catch (e: IOException) {
            Log.e(TAG, "Erro ao escrever dados no CSV", e)
        }
    }

    private fun parseJsonToCsvLine(payloadJson: String): String {
        return payloadJson
            .replace("{", "")
            .replace("}", "")
            .split(',')
            .joinToString(",") {
                it.substringAfter(':').trim() // Pega apenas o valor após o ":"
            }
    }
}