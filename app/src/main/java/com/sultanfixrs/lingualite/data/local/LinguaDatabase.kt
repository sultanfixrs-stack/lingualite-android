package com.sultanfixrs.lingualite.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [SrsCardEntity::class], version = 1, exportSchema = false)
abstract class LinguaDatabase : RoomDatabase() {
    abstract fun srsCardDao(): SrsCardDao

    companion object {
        @Volatile
        private var INSTANCE: LinguaDatabase? = null

        fun getInstance(context: Context): LinguaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LinguaDatabase::class.java,
                    "lingualite.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
