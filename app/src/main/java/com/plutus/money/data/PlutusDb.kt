package com.plutus.money.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Transaction::class, Category::class, Budget::class, BankCategoryRule::class, CapturedNotification::class, BalanceAnchor::class, Bill::class, BillPayment::class, SplitShare::class],
    version = 8,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4), AutoMigration(from = 4, to = 5), AutoMigration(from = 5, to = 6), AutoMigration(from = 6, to = 7), AutoMigration(from = 7, to = 8)],
    exportSchema = true,
)
abstract class PlutusDb : RoomDatabase() {
    abstract fun dao(): PlutusDao

    companion object {
        fun create(ctx: Context): PlutusDb {
            return Room.databaseBuilder(ctx, PlutusDb::class.java, "plutus.db")
                .addCallback(object : Callback() {
                    // Synchronous, on the creating connection, so no capture can run before the seed exists.
                    override fun onCreate(db: SupportSQLiteDatabase) = seed(db)
                })
                .build()
        }
    }
}
