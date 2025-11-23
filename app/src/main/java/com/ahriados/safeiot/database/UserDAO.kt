package com.ahriados.safeiot.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.ahriados.safeiot.models.BluetoothDevice
import com.ahriados.safeiot.models.User
import com.ahriados.safeiot.models.UserWithDevice

@Dao
interface UserDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: User)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBluetoothDevice(device: BluetoothDevice)

    @Transaction
    @Query("SELECT * FROM User WHERE uuid = :uuid LIMIT 1")
    suspend fun getUserWithDevice(uuid: String): UserWithDevice?

    @Query("SELECT * FROM User LIMIT 1")
    suspend fun getAnyUser(): User?

    @Query("UPDATE User SET bluetoothAddress = :address WHERE uuid = :uuid")
    suspend fun updateBluetoothAddress(uuid: String, address: String?)

    @Query("DELETE FROM User WHERE uuid = :uuid")
    suspend fun deleteUser(uuid: String)

    @Query("DELETE FROM User")
    suspend fun deleteAll()
}

