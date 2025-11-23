package com.ahriados.safeiot.ui

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.companion.AssociationRequest
import android.companion.BluetoothLeDeviceFilter
import android.companion.CompanionDeviceManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.IntentSender
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Button
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.ahriados.safeiot.R
import com.ahriados.safeiot.database.LocalDataBase
import com.ahriados.safeiot.models.BluetoothDevice
import com.ahriados.safeiot.services.BleForegroundService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.regex.Pattern

class ConnectActivity : AppCompatActivity() {

    private val TAG = "ConnectActivity"
    private lateinit var deviceManager: CompanionDeviceManager
    private lateinit var chooserLauncher: ActivityResultLauncher<IntentSenderRequest>

    private val connectionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == BleForegroundService.ACTION_GATT_CONNECTED) {

                // ➡️ VERIFICAÇÃO CHAVE: Só inicia se a MainActivity NÃO estiver rodando
                if (!MainActivity.isRunning) {

                    val mainIntent = Intent(context, MainActivity::class.java)

                    // Não é estritamente necessário, mas pode ajudar a garantir que a pilha está limpa
                    // se o BroadcastReceiver fosse global (mas aqui não é o caso).
                    // mainIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

                    startActivity(mainIntent)

                    // Fecha a ConnectActivity, pois a conexão foi estabelecida
                    finish()
                } else {
                    // A MainActivity JÁ está aberta e visível (isRunning é true).
                    // Apenas feche a ConnectActivity, mas sem iniciar a MainActivity.
                    Log.d(TAG, "MainActivity já está visível. Fechando ConnectActivity.")
                    finish()
                }
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_connect)

        deviceManager = getSystemService(CompanionDeviceManager::class.java)

        chooserLauncher = registerForActivityResult(
            ActivityResultContracts.StartIntentSenderForResult()
        ) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val associations = getAssociations()
                Log.i(TAG, "Associação concluída com sucesso: $associations")
                startBleServiceIfPaired()
            } else {
                Log.w(TAG, "Associação cancelada pelo usuário.")
            }
        }

        findViewById<Button>(R.id.btnPair).setOnClickListener {
            startAssociation()
        }

        LocalBroadcastManager.getInstance(this).registerReceiver(connectionReceiver,
            IntentFilter(BleForegroundService.ACTION_GATT_CONNECTED)
        )
    }

    private fun startAssociation() {
        val bluetoothAdapter = BluetoothAdapter.getDefaultAdapter()

        if (bluetoothAdapter == null) {
            Log.e(TAG, "Dispositivo sem suporte a Bluetooth.")
            return
        }

        if (!bluetoothAdapter.isEnabled) {
            if (ActivityCompat.checkSelfPermission(
                    this,
                    Manifest.permission.BLUETOOTH_CONNECT
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), REQ_BT_CONNECT)
                return
            }

            try {
                val enableBtIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
                startActivity(enableBtIntent)
            } catch (e: SecurityException) {
                Log.e(TAG, "Permissão BLUETOOTH_CONNECT não concedida para habilitar o Bluetooth", e)
            }
        }

        val deviceFilter = BluetoothLeDeviceFilter.Builder()
            .setNamePattern(Pattern.compile(""))
            .build()

        val request = AssociationRequest.Builder()
            .addDeviceFilter(deviceFilter)
            .setSingleDevice(false)
            .build()

        Log.i(TAG, "Iniciando processo de associação BLE...")

        deviceManager.associate(
            request,
            object : CompanionDeviceManager.Callback() {
                override fun onDeviceFound(chooserLauncherIntent: IntentSender) {
                    try {
                        val request = IntentSenderRequest.Builder(chooserLauncherIntent).build()
                        chooserLauncher.launch(request)
                    } catch (e: Exception) {
                        Log.e(TAG, "Erro ao iniciar chooser de associação", e)
                    }
                }

                override fun onFailure(error: CharSequence?) {
                    Log.e(TAG, "Falha na associação: $error")
                }
            },
            null
        )
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun getAssociations(): List<BluetoothDevice> {
        try {
            val associations = deviceManager.myAssociations.map { BluetoothDevice(it.deviceMacAddress.toString(), it.displayName.toString()) }
            return associations
        } catch (e: NoSuchMethodError) {
            return deviceManager.associations.map { BluetoothDevice(it, "(No data)") }
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun startBleServiceIfPaired() {
        val associated = getAssociations()
        if (associated.isNotEmpty()) {
            val device = associated.first()
            val intent = Intent(this, BleForegroundService::class.java).apply {
                putExtra(BleForegroundService.EXTRA_DEVICE_ADDRESS, device.address)
            }

            Log.i(TAG, "Iniciando serviço BLE para o dispositivo ${device.address}")
            CoroutineScope(Dispatchers.IO).launch {
                val userDao = LocalDataBase.getDatabase(this@ConnectActivity).userDao()
                userDao.insertBluetoothDevice(device)
                userDao.updateBluetoothAddress("1", device.address)
            }
            startForegroundService(intent)
        } else {
            Log.w(TAG, "Nenhum dispositivo associado encontrado. Faça o pareamento primeiro.")
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_BT_CONNECT &&
            grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED
        ) {
            Log.i(TAG, "Permissão BLUETOOTH_CONNECT concedida. Tentando novamente iniciar associação.")
            startAssociation()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        LocalBroadcastManager.getInstance(this).unregisterReceiver(connectionReceiver)
    }

    companion object {
        private const val REQUEST_ASSOCIATE = 42
        private const val REQ_BT_CONNECT = 43
    }
}
