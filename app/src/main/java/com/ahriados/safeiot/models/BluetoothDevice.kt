package com.ahriados.safeiot.models

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "BluetoothDevice")
data class BluetoothDevice(
    @PrimaryKey(autoGenerate = false)
    var address: String,
    var name: String
)
