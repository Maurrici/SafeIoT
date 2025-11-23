package com.ahriados.safeiot.util

import android.widget.Button

// MqttStateController.kt

object MqttUtil {
    private const val TAG = "MqttStateController"

    @Volatile
    var isMqttPublishingEnabled: Boolean = false
        private set

    fun enablePublishing() {
        isMqttPublishingEnabled = true
        println("$TAG: Publicação MQTT ativada.")
    }

    fun disablePublishing() {
        isMqttPublishingEnabled = false
        println("$TAG: Publicação MQTT desativada.")
    }

    fun updateButtonText(button: Button) {
        button.text = if (isMqttPublishingEnabled) {
            "Desativar Publicação MQTT"
        } else {
            "Ativar Publicação MQTT"
        }
    }
}