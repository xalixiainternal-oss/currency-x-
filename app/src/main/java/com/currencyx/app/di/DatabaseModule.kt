package com.currencyx.app.di

import android.content.Context
import androidx.room.Room
import com.currencyx.app.data.local.AppDatabase
import com.currencyx.app.data.local.VaultDao
import com.currencyx.app.security.EncryptionHelper
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import net.sqlcipher.database.SQLiteDatabase
import net.sqlcipher.database.SupportFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    /** Room on top of SQLCipher; the passphrase is random and lives in EncryptedSharedPreferences. */
    @Provides @Singleton
    fun database(@ApplicationContext context: Context, crypto: EncryptionHelper): AppDatabase {
        SQLiteDatabase.loadLibs(context)
        return Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.NAME)
            .openHelperFactory(SupportFactory(crypto.databasePassphrase()))
            .build()
    }

    @Provides
    fun vaultDao(db: AppDatabase): VaultDao = db.vaultDao()
}
