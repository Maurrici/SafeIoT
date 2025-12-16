package com.ahriados.safeiot.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.ahriados.safeiot.models.BluetoothDevice
import com.ahriados.safeiot.models.User
import com.ahriados.safeiot.util.Converters

@Database(
    entities = [User::class, BluetoothDevice::class],
    version = 3,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class LocalDataBase: RoomDatabase() {
    abstract fun userDao(): UserDao

    companion object {

        @Volatile
        private var INSTANCE: LocalDataBase? = null

        fun getDatabase(context: Context): LocalDataBase {
            return INSTANCE ?: synchronized(this) {

                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    LocalDataBase::class.java,
                    "safeiot_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()

                INSTANCE = instance
                instance
            }
        }
    }
}