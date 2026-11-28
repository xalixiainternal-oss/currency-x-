package com.currencyx.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [VaultItem::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun vaultDao(): VaultDao

    companion object {
        const val NAME = "vault.db"
    }
}
