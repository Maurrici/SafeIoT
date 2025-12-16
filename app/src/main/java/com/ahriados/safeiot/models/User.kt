package com.ahriados.safeiot.models

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(
    tableName = "User",
    foreignKeys = [
        ForeignKey(
            entity = BluetoothDevice::class,
            parentColumns = ["address"],
            childColumns = ["bluetoothAddress"],
            onDelete = ForeignKey.SET_NULL
        )
    ]
)
data class User(
    @PrimaryKey(autoGenerate = false)
    var uuid: String = "",
    var name: String = "",
    var email: String = "",
    var profileType: String = "",
    var associatedIds: List<String> = emptyList(),
    var bluetoothAddress: String? = null
)

data class UserWithDevice(
    @Embedded val user: User,
    @Relation(
        parentColumn = "bluetoothAddress",
        entityColumn = "address"
    )
    val device: BluetoothDevice?
)
