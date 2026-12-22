package com.codesun.sungrab.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        HistoryEntity::class,
        DownloadTaskEntity::class,
        EngineUpdateEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class SunGrabDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
    abstract fun downloadTaskDao(): DownloadTaskDao
    abstract fun engineUpdateDao(): EngineUpdateDao

    companion object {
        @Volatile
        private var INSTANCE: SunGrabDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE download_tasks ADD COLUMN secondaryDownloadUrl TEXT")
                db.execSQL("ALTER TABLE download_tasks ADD COLUMN requestUserAgent TEXT")
                db.execSQL("ALTER TABLE download_tasks ADD COLUMN requestReferer TEXT")
                db.execSQL("ALTER TABLE download_tasks ADD COLUMN requestCookie TEXT")
            }
        }

        fun getInstance(context: Context): SunGrabDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SunGrabDatabase::class.java,
                    "sungrab_local.db"
                ).addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
