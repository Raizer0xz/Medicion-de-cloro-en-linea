package com.example.medicindecloroenlnea.data.local.room

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.medicindecloroenlnea.data.local.CloroSchemaMigration
import com.example.medicindecloroenlnea.data.local.CloroLocalDatabase

@Database(
    entities = [
        GranjaRoomEntity::class,
        PuntoRoomEntity::class,
        MedicionRoomEntity::class,
        AlertaRoomEntity::class
    ],
    version = CloroLocalDatabase.DATABASE_VERSION,
    exportSchema = false
)
abstract class CloroRoomDatabase : RoomDatabase() {
    abstract fun puntoDao(): PuntoRoomDao

    companion object {
        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                CloroSchemaMigration.upgradeFromVersionOne { db.execSQL(it) }
            }
        }

        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                CloroSchemaMigration.upgradeFromVersionTwo { db.execSQL(it) }
            }
        }

        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                CloroSchemaMigration.upgradeFromVersionThree { db.execSQL(it) }
            }
        }

        internal val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                CloroSchemaMigration.upgradeFromVersionFour { db.execSQL(it) }
            }
        }

        internal val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                CloroSchemaMigration.upgradeFromVersionFive { db.execSQL(it) }
            }
        }

        @Volatile
        private var instance: CloroRoomDatabase? = null

        fun getInstance(context: Context): CloroRoomDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    CloroRoomDatabase::class.java,
                    CloroLocalDatabase.DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .addMigrations(MIGRATION_2_3)
                    .addMigrations(MIGRATION_3_4)
                    .addMigrations(MIGRATION_4_5)
                    .addMigrations(MIGRATION_5_6)
                    .build()
                    .also { instance = it }
            }
    }
}
