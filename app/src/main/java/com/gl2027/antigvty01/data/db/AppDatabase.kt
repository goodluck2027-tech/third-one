package com.gl2027.antigvty01.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.gl2027.antigvty01.data.model.BondDueEntity
import com.gl2027.antigvty01.data.model.DocumentRecordEntity
import com.gl2027.antigvty01.data.model.LedgerEntryEntity
import com.gl2027.antigvty01.data.model.ServiceRateEntity

@Database(
    entities = [
        BondDueEntity::class,
        LedgerEntryEntity::class,
        ServiceRateEntity::class,
        DocumentRecordEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun bondDueDao(): BondDueDao
    abstract fun ledgerDao(): LedgerDao
    abstract fun serviceRateDao(): ServiceRateDao
    abstract fun documentRecordDao(): DocumentRecordDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "gl2027_antigvty01.db"
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
        }
    }
}
