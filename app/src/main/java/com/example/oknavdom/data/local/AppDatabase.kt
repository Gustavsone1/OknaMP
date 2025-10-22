package com.example.oknavdom.data.local

import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import android.content.Context

@Database(
    entities = [PendingRequestEntity::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    
    abstract fun pendingRequestDao(): PendingRequestDao
    
    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null
        
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Удаляем колонку maxRetries
                db.execSQL("CREATE TABLE pending_requests_new (id TEXT NOT NULL PRIMARY KEY, type TEXT NOT NULL, orderNames TEXT NOT NULL, timestamp INTEGER NOT NULL, retryCount INTEGER NOT NULL DEFAULT 0)")
                db.execSQL("INSERT INTO pending_requests_new (id, type, orderNames, timestamp, retryCount) SELECT id, type, orderNames, timestamp, retryCount FROM pending_requests")
                db.execSQL("DROP TABLE pending_requests")
                db.execSQL("ALTER TABLE pending_requests_new RENAME TO pending_requests")
            }
        }
        
        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "okna_database"
                )
                .addMigrations(MIGRATION_1_2)
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
