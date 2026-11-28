package com.currencyx.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VaultDao {
    // Types are passed as enum names (strings); pass the same type twice for a single type.
    @Query("SELECT * FROM vault_items WHERE profile = :profile AND type IN (:typeA, :typeB) ORDER BY createdAt DESC")
    fun observe(profile: String, typeA: String, typeB: String): Flow<List<VaultItem>>

    @Query("SELECT * FROM vault_items WHERE id = :id AND profile = :profile")
    suspend fun get(id: Long, profile: String): VaultItem?

    @Query("SELECT * FROM vault_items WHERE profile = :profile")
    suspend fun all(profile: String): List<VaultItem>

    @Insert suspend fun insert(item: VaultItem): Long
    @Update suspend fun update(item: VaultItem)
    @Delete suspend fun delete(item: VaultItem)

    @Query("DELETE FROM vault_items WHERE profile = :profile")
    suspend fun deleteProfile(profile: String)
}
