package com.ahriados.safeiot.ui

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.ahriados.safeiot.R
import com.ahriados.safeiot.database.LocalDataBase
import com.ahriados.safeiot.models.User
import com.ahriados.safeiot.services.BleForegroundService
import com.ahriados.safeiot.util.MqttUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {
    private val TAG = "MainActivity"
    private lateinit var lvDataLog: ListView
    private val dataLogList = mutableListOf<String>()
    private lateinit var dataAdapter: ArrayAdapter<String>
    private var fileNumber = System.currentTimeMillis()

    private val REQUEST_CODE_BLE_PERMISSIONS = 1001

    companion object {
        var isRunning = false
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == BleForegroundService.ACTION_DATA_AVAILABLE) {
                val data = intent.getByteArrayExtra(BleForegroundService.EXTRA_DATA)
                val payloadJson = data?.decodeToString() ?: "Erro de leitura"

                Log.i(TAG, "Data received in UI: $payloadJson")
                val timestamp = android.text.format.DateFormat.format("HH:mm:ss", System.currentTimeMillis())
                dataLogList.add("[$timestamp] $payloadJson")
                //CsvDataUtil.appendData(timestamp.toString(), payloadJson)

                if (dataLogList.size > 10) {
                    dataLogList.removeAt(0)
                }

                dataAdapter.notifyDataSetChanged()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        lvDataLog = findViewById(R.id.lvDataLog)
        dataAdapter = ArrayAdapter(
            this,
            android.R.layout.simple_list_item_1,
            dataLogList
        )
        lvDataLog.adapter = dataAdapter

        checkAndRequestPermissions()

        val btnOpenConnect = findViewById<Button>(R.id.btnOpenConnect)
        btnOpenConnect.setOnClickListener {
            startActivity(Intent(this, ConnectActivity::class.java))
        }

        val btnToogleMqtt = findViewById<Button>(R.id.btnToogleMqtt)
        MqttUtil.updateButtonText(btnToogleMqtt)
        btnToogleMqtt.setOnClickListener {
            if (MqttUtil.isMqttPublishingEnabled) {
                MqttUtil.disablePublishing()
                //fileNumber = System.currentTimeMillis()
            } else {
                //CsvDataUtil.createNewLogFile(applicationContext, fileNumber)
                MqttUtil.enablePublishing()
            }
            MqttUtil.updateButtonText(btnToogleMqtt)
        }

        LocalBroadcastManager.getInstance(this).registerReceiver(receiver, IntentFilter(BleForegroundService.ACTION_DATA_AVAILABLE))

        verifyRegistratedUser()
    }

    override fun onResume() {
        super.onResume()
        isRunning = true
        CoroutineScope(Dispatchers.IO).launch {
            val userDao = LocalDataBase.getDatabase(this@MainActivity).userDao()
            val userDevice = userDao.getUserWithDevice("1")

            if(userDevice?.device != null) {
                withContext(Dispatchers.Main) {
                    val textView = findViewById<TextView>(R.id.deviceConnected)
                    textView.visibility = View.VISIBLE
                    textView.text = "Conectado a: ${userDevice.device.name}"
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        isRunning = false
    }

    override fun onDestroy() {
        super.onDestroy()
        LocalBroadcastManager.getInstance(this).unregisterReceiver(receiver)
    }

    private fun verifyRegistratedUser() {
        CoroutineScope(Dispatchers.IO).launch {
            val userDao = LocalDataBase.getDatabase(this@MainActivity).userDao()
            val userDevice = userDao.getUserWithDevice("1")

            if (userDevice?.device != null) {
                withContext(Dispatchers.Main) {
                    val intent = Intent(this@MainActivity, BleForegroundService::class.java).apply {
                        putExtra(BleForegroundService.EXTRA_DEVICE_ADDRESS, userDevice.device.address)
                    }

                    Log.i(TAG, "Iniciando serviço BLE para o dispositivo ${userDevice.device.address}")
                    startForegroundService(intent)
                }
            } else if(userDevice?.user == null) {
                val userTest = User("1", "Teste", "teste@gmail.com")
                userDao.insertUser(userTest)
            }
        }
    }

    // ----------------------------------------------------------------------
    // LÓGICA DE PERMISSÕES
    // ----------------------------------------------------------------------

    /**
     * Verifica e solicita permissões de tempo de execução necessárias para BLE e Notificações.
     */
    private fun checkAndRequestPermissions() {
        val permissionsToRequest = mutableListOf<String>()

        // Android 12+ (API 31)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.BLUETOOTH_CONNECT)
            }
            if (checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.BLUETOOTH_SCAN)
            }
        }
        // Android 11 e anteriores (requer Localização Fina para escaneamento)
        else {
            if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }

        // Android 13+ (API 33) para notificações FGS
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        if (permissionsToRequest.isNotEmpty()) {
            ActivityCompat.requestPermissions(
                this,
                permissionsToRequest.toTypedArray(),
                REQUEST_CODE_BLE_PERMISSIONS
            )
        } else {
            Log.i(TAG, "Todas as permissões BLE/Notificação já estão concedidas.")
        }
    }

    /**
     * Lida com o resultado da solicitação de permissões.
     */
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == REQUEST_CODE_BLE_PERMISSIONS) {
            var allGranted = true
            for (result in grantResults) {
                if (result != PackageManager.PERMISSION_GRANTED) {
                    allGranted = false
                    break
                }
            }

            if (allGranted) {
                Log.i(TAG, "Permissões BLE/Notificação concedidas com sucesso.")
                Toast.makeText(this, "Permissões concedidas!", Toast.LENGTH_SHORT).show()
            } else {
                Log.e(TAG, "Algumas permissões BLE/Notificação foram negadas.")
                Toast.makeText(this, "Permissões negadas. O BLE pode não funcionar.", Toast.LENGTH_LONG).show()
            }
        }
    }
}