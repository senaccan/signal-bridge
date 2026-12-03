package com.signalbridge.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

/**
 * SinyalKöprüsü ortak Room veritabanı (M0 altyapısı).
 * Tüm 5 tablo burada tanımlıdır; her modül kendi DAO'sunu kullanır.
 */
@Database(
    entities = [
        MedicalCardEntity::class,
        EmergencyContactEntity::class,
        KitItemEntity::class,
        MessageLogEntity::class,
        SosEventEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(DatabaseConverters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun medicalCardDao(): MedicalCardDao
    abstract fun emergencyContactDao(): EmergencyContactDao
    abstract fun kitItemDao(): KitItemDao
    abstract fun messageLogDao(): MessageLogDao
    abstract fun sosEventDao(): SosEventDao

    companion object {
        private const val DATABASE_NAME = "signal_bridge.db"

        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
