package com.ahriados.safeiot.services

import android.content.Context
import android.util.Log
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken
import org.eclipse.paho.client.mqttv3.MqttCallback
import org.eclipse.paho.client.mqttv3.MqttClient
import org.eclipse.paho.client.mqttv3.MqttConnectOptions
import org.eclipse.paho.client.mqttv3.MqttException
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import javax.net.ssl.SSLSocketFactory

class MqttClientService(private val context: Context) {

    private val TAG = "MqttClientManager"
    private lateinit var mqttClient: MqttClient

    private val MQTT_HOST = "4f97c41ebc1e4119a1b005fe735cd462.s1.eu.hivemq.cloud"
    private val MQTT_PORT = 8883
    private val MQTT_BROKER = "ssl://$MQTT_HOST:$MQTT_PORT"
    private val CLIENT_ID = "Android-SafeIoT-Client-${System.currentTimeMillis()}"
    private val USERNAME = "detector_queda"
    private val PASSWORD = "trabalhoIOT1"
    private val TOPIC_DATA = "data"

    init {
        try {
            mqttClient = MqttClient(MQTT_BROKER, CLIENT_ID, MemoryPersistence())
            mqttClient.setCallback(object : MqttCallback {
                override fun connectionLost(cause: Throwable?) {
                    Log.w(TAG, "Conexão MQTT perdida: ${cause?.message}")
                    connect()
                }

                override fun messageArrived(topic: String?, message: MqttMessage?) {
                    Log.i(TAG, "Mensagem recebida: ${topic}: ${message.toString()}")
                }

                override fun deliveryComplete(token: IMqttDeliveryToken?) {
                    Log.d(TAG, "Entrega de mensagem completa.")
                }
            })
        } catch (e: MqttException) {
            Log.e(TAG, "Erro ao inicializar cliente MQTT", e)
        }
    }

    fun connect() {
        if (mqttClient.isConnected) return

        try {
            val options = MqttConnectOptions()
            options.userName = USERNAME
            options.password = PASSWORD.toCharArray()
            options.isCleanSession = true
            options.socketFactory = SSLSocketFactory.getDefault()
            options.connectionTimeout = 30
            options.keepAliveInterval = 60

            Log.i(TAG, "Tentando conectar ao broker MQTT...")
            mqttClient.connect(options)

            if (mqttClient.isConnected) {
                Log.i(TAG, "Conectado ao HiveMQ Cloud com sucesso!")
            } else {
                Log.e(TAG, "Falha na conexão após token.waitForCompletion.")
            }

        } catch (e: MqttException) {
            Log.e(TAG, "Erro de conexão MQTT (código ${e.reasonCode})", e)
        }
    }

    fun publish(payloadJson: String) {
        if (!mqttClient.isConnected) {
            Log.w(TAG, "Cliente MQTT não conectado. Tentando reconectar...")
            connect()
            if (!mqttClient.isConnected) return
        }

        try {
            val message = MqttMessage(payloadJson.toByteArray())
            message.qos = 1
            message.isRetained = false

            Log.d(TAG, "Publicando dados: $payloadJson")
            mqttClient.publish(TOPIC_DATA, message)

        } catch (e: MqttException) {
            Log.e(TAG, "Erro ao publicar mensagem", e)
        }
    }

    fun disconnect() {
        try {
            if (mqttClient.isConnected) {
                mqttClient.disconnect()
                Log.i(TAG, "Desconectado do broker MQTT.")
            }
        } catch (e: MqttException) {
            Log.e(TAG, "Erro ao desconectar MQTT", e)
        }
    }
}