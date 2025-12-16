package com.ahriados.safeiot.services

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.ahriados.safeiot.R
import com.ahriados.safeiot.database.LocalDataBase
import com.ahriados.safeiot.ui.ConnectActivity
import com.ahriados.safeiot.util.MqttUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class BleForegroundService : Service() {

    companion object {
        private const val TAG = "BleForegroundService"
        private const val CHANNEL_ID = "BLE_SERVICE_CHANNEL"
        private const val NOTIF_ID = 101

        const val EXTRA_DEVICE_ADDRESS = "extra_device_address"
        const val ACTION_DATA_AVAILABLE = "com.ahriados.safeiot.ACTION_DATA_AVAILABLE"
        const val ACTION_GATT_CONNECTED = "com.ahriados.safeiot.ACTION_GATT_CONNECTED"
        const val EXTRA_DATA = "com.ahriados.safeiot.EXTRA_DATA"

        private const val ESP32_SERVICE_UUID = "12345678-1234-1234-1234-1234567890ab"
        private const val ESP32_CHAR_UUID = "87654321-4321-4321-4321-0987654321ba"
        private const val TARGET_MTU_SIZE = 100
    }

    private var bluetoothGatt: BluetoothGatt? = null
    private var bluetoothAdapter: BluetoothAdapter? = null
    private var mqttManager: MqttClientService? = null
    private val MIN_UPDATE_INTERVAL_MS = 40L
    private var lastUpdateTime = 0L

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)
    private var cachedPatientId: String? = null

    override fun onCreate() {
        super.onCreate()
        bluetoothAdapter = (getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter
        createNotificationChannel()
        loadPatientId()

        mqttManager = MqttClientService(applicationContext)
        mqttManager?.connect()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val deviceAddress = intent?.getStringExtra(EXTRA_DEVICE_ADDRESS)
        if (deviceAddress == null) {
            Log.e(TAG, "Nenhum endereço de dispositivo fornecido")
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(NOTIF_ID, buildNotification("Conectando ao dispositivo..."))

        val device = bluetoothAdapter?.getRemoteDevice(deviceAddress.uppercase())
        if (device != null) {
            connectToDevice(device)
        } else {
            Log.e(TAG, "Dispositivo BLE não encontrado: $deviceAddress")
            stopSelf()
        }

        return START_STICKY
    }

    private fun connectToDevice(device: BluetoothDevice) {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT)
            != PackageManager.PERMISSION_GRANTED
        ) {
            Log.e(TAG, "Permissão BLUETOOTH_CONNECT não concedida.")
            stopSelf()
            return
        }

        try {
            bluetoothGatt = device.connectGatt(this, false, gattCallback)
        } catch (se: SecurityException) {
            Log.e(TAG, "Falha ao conectar (SecurityException): ${se.message}")
            stopSelf()
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {

        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            super.onConnectionStateChange(gatt, status, newState)
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    Log.i(TAG, "Conectado ao dispositivo")
                    updateNotification("Conectado — descobrindo serviços...")
                    try {
                        if (ActivityCompat.checkSelfPermission(
                                this@BleForegroundService,
                                Manifest.permission.BLUETOOTH_CONNECT
                            ) == PackageManager.PERMISSION_GRANTED
                        ) {
                            gatt.discoverServices()
                        }
                    } catch (se: SecurityException) {
                        Log.e(TAG, "discoverServices falhou: ${se.message}")
                    }
                }

                BluetoothProfile.STATE_DISCONNECTED -> {
                    Log.w(TAG, "Desconectado do dispositivo")
                    updateNotification("Desconectado")
                    stopSelf()
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            super.onServicesDiscovered(gatt, status)
            if (status == BluetoothGatt.GATT_SUCCESS) {
                Log.i(TAG, "Serviços descobertos")
                //requestMtuChange(gatt, TARGET_MTU_SIZE)

                updateNotification("Serviços descobertos — solicitando MTU...")
                LocalBroadcastManager.getInstance(this@BleForegroundService).sendBroadcast(Intent(ACTION_GATT_CONNECTED))
                enableNotifications(gatt)
            } else {
                Log.e(TAG, "Falha ao descobrir serviços: $status")
            }
        }

        private fun enableNotifications(gatt: BluetoothGatt) {
            val service = gatt.getService(UUID.fromString(ESP32_SERVICE_UUID))
            if (service == null) {
                Log.e(TAG, "Serviço com UUID $ESP32_SERVICE_UUID não encontrado!")
                updateNotification("Serviço não encontrado")
                return
            }
            updateNotification("Serviço Ok")

            val characteristic = service.getCharacteristic(UUID.fromString(ESP32_CHAR_UUID))
            if (characteristic == null) {
                Log.e(TAG, "Característica com UUID $ESP32_CHAR_UUID não encontrada!")
                updateNotification("Característica não encontrada")
                return
            }

            updateNotification("Característica Ok")

            try {
                if (ActivityCompat.checkSelfPermission(
                        this@BleForegroundService,
                        Manifest.permission.BLUETOOTH_CONNECT
                    ) == PackageManager.PERMISSION_GRANTED
                ) {
                    val properties = characteristic.properties
                    if (properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY == 0) {
                        Log.e(TAG, "Característica não suporta NOTIFY.")
                        updateNotification("Característica não suporta NOTIFY.")
                        return
                    }

                    gatt.setCharacteristicNotification(characteristic, true)

                    val CCC_DESCRIPTOR_UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

                    val descriptor = characteristic.getDescriptor(CCC_DESCRIPTOR_UUID)
                    descriptor?.let {
                        it.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                        gatt.writeDescriptor(it)
                    } ?: Log.e(TAG, "Descritor CCCD (2902) não encontrado!")
                }
            } catch (se: SecurityException) {
                Log.e(TAG, "Falha ao ativar notificações: ${se.message}")
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt?, mtu: Int, status: Int) {
            super.onMtuChanged(gatt, mtu, status)

            if (status == BluetoothGatt.GATT_SUCCESS) {
                Log.i(TAG, "MTU alterada com sucesso para: $mtu")
                updateNotification("Serviços descobertos — Ouvindo dados...")
            } else {
                Log.e(TAG, "Falha ao alterar MTU. Status: $status, valor atual: $mtu")
                updateNotification("Falha ao alterar MTU.")
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            super.onCharacteristicChanged(gatt, characteristic)
            val currentTime = System.currentTimeMillis()

            if (currentTime - lastUpdateTime < MIN_UPDATE_INTERVAL_MS) {
                Log.d(TAG, "Dado descartado devido ao Rate Limiting.")
                return
            }

            lastUpdateTime = currentTime

            val data = characteristic.value
            val payloadJson = data?.decodeToString() ?: ""

            if (payloadJson.isNotEmpty() && MqttUtil.isMqttPublishingEnabled) {
                Log.i(TAG, "Dado recebido: $payloadJson")
                updateNotification("Último dado: $payloadJson")

                serviceScope.launch {
                    try {
                        val patientId = cachedPatientId ?: withContext(Dispatchers.IO) {
                            val user = LocalDataBase.getDatabase(applicationContext).userDao().getAnyUser()
                            user?.uuid.also { cachedPatientId = it }
                        }

                        val enrichedPayload = if (patientId != null) {
                            insertPatientIdToJson(payloadJson, patientId)
                        } else {
                            payloadJson
                        }

                        mqttManager?.publish(enrichedPayload)
                        Log.d(TAG, "MQTT: Publicação de dado enviada para o IO thread.")

                        broadcastUpdate(data)
                    } catch (e: Exception) {
                        Log.e(TAG, "MQTT: Erro ao publicar em background", e)
                    }
                }
            }

        }
    }

    private fun updateNotification(text: String) {
        val nm = NotificationManagerCompat.from(this)
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            Log.w(TAG, "Permissão POST_NOTIFICATIONS não concedida.")
            return
        }
        nm.notify(NOTIF_ID, buildNotification(text))
    }

    private fun buildNotification(text: String): Notification {
        val notificationIntent = Intent(this, ConnectActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            notificationIntent,
            PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("SafeIoT - Monitorando dispositivo")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "SafeIoT BLE Service",
                NotificationManager.IMPORTANCE_LOW
            )
            channel.description = "Canal usado para o serviço BLE do SafeIoT"
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun broadcastUpdate(data: ByteArray?) {
        val intent = Intent(ACTION_DATA_AVAILABLE)
        intent.putExtra(EXTRA_DATA, data)
        LocalBroadcastManager.getInstance(this).sendBroadcast(intent)
    }

    private fun requestMtuChange(gatt: BluetoothGatt, mtu: Int) {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT)
            != PackageManager.PERMISSION_GRANTED) {
            return
        }
        if (!gatt.requestMtu(mtu)) {
            Log.e(TAG, "Falha ao enviar solicitação de MTU.")
        }
    }

    private fun loadPatientId() {
        serviceScope.launch(Dispatchers.IO) {
            val userDao = LocalDataBase.getDatabase(applicationContext).userDao()
            val user = userDao.getAnyUser()
            cachedPatientId = user?.uuid
        }
    }

    private fun insertPatientIdToJson(json: String, id: String): String {
        return try {
            if (json.trim().startsWith("{")) {
                "{\"patient_id\":\"$id\", ${json.trim().substring(1)}"
            } else {
                json
            }
        } catch (e: Exception) {
            json
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            serviceJob.cancel()
            bluetoothGatt?.close()
        } catch (se: SecurityException) {
            Log.e(TAG, "Erro ao fechar GATT: ${se.message}")
        }
        Log.i(TAG, "Serviço BLE finalizado.")
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
