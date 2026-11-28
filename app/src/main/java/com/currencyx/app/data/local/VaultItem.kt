package com.currencyx.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.currencyx.app.domain.model.ItemType
import com.currencyx.app.domain.model.Profile

/**
 * Metadata row for one encrypted blob. The row lives in the SQLCipher database;
 * the blob itself is an encrypted file named [storedName] (random UUID, so the
 * real file name never touches the file system).
 */
@Entity(tableName = "vault_items", indices = [Index("profile")])
data class VaultItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profile: Profile,
    val type: ItemType,
    val displayName: String,
    val storedName: String,
    val thumbName: String?,
    val mimeType: String,
    val sizeBytes: Long,
    val createdAt: Long
)
