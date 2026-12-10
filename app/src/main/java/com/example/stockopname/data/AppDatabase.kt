package com.example.stockopname.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Item::class, OpnameSession::class, CountEntry::class, ScanLog::class],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun itemDao(): ItemDao
    abstract fun sessionDao(): SessionDao
    abstract fun countDao(): CountDao
    abstract fun scanLogDao(): ScanLogDao

    companion object {
        /** v1 -> v2: tabel riwayat scan. Data lama tetap utuh. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `scan_logs` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`sessionId` INTEGER NOT NULL, `barcode` TEXT NOT NULL, `name` TEXT, " +
                        "`qty` REAL NOT NULL, `total` REAL NOT NULL, `mode` TEXT NOT NULL, `time` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`sessionId`) REFERENCES `sessions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_scan_logs_sessionId` ON `scan_logs` (`sessionId`)")
            }
        }

        @Volatile private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, AppDatabase::class.java, "stock_opname.db"
            ).addMigrations(MIGRATION_1_2).build().also { instance = it }
        }
    }
}
