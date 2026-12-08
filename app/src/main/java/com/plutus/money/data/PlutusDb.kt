package com.plutus.money.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [Transaction::class, Category::class, Budget::class, BankCategoryRule::class, CapturedNotification::class],
    version = 1,
    exportSchema = true,
)
abstract class PlutusDb : RoomDatabase() {
    abstract fun dao(): PlutusDao

    companion object {
        fun create(ctx: Context): PlutusDb {
            lateinit var db: PlutusDb
            db = Room.databaseBuilder(ctx, PlutusDb::class.java, "plutus.db")
                .addCallback(object : Callback() {
                    override fun onCreate(sql: SupportSQLiteDatabase) {
                        CoroutineScope(Dispatchers.IO).launch { db.withTransaction { seed(db.dao()) } }
                    }
                })
                .build()
            return db
        }
    }
}
