package com.currencyx.app.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.LruCache
import androidx.exifinterface.media.ExifInterface
import com.currencyx.app.data.local.AppDatabase
import com.currencyx.app.data.local.VaultDao
import com.currencyx.app.data.local.VaultItem
import com.currencyx.app.domain.model.ItemType
import com.currencyx.app.domain.model.Profile
import com.currencyx.app.security.EncryptionHelper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * All encrypted file operations.
 *
 * Layout (app-private internal storage, never scanned by MediaStore, plus a .nomedia marker):
 *   files/vault/<real|decoy>/<uuid>.vault   encrypted content
 *   files/vault/<real|decoy>/thumbs/<uuid>.thumb   encrypted JPEG thumbnails
 * Metadata (names, types, sizes) sits in the SQLCipher database.
 */
@Singleton
class VaultRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: AppDatabase,
    private val dao: VaultDao,
    private val crypto: EncryptionHelper
) {
    private val resolver get() = context.contentResolver

    // Small RAM cache of decrypted thumbnails (~6 MB) so scrolling doesn't decrypt again and again.
    // Wiped when the vault closes.
    private val thumbCache = object : LruCache<Long, ByteArray>(6 * 1024 * 1024) {
        override fun sizeOf(key: Long, value: ByteArray) = value.size
    }

    fun clearThumbCache() = thumbCache.evictAll()

    // ---------------------------------------------------------------- paths

    private fun root(): File = File(context.filesDir, VAULT_ROOT).also {
        if (!it.exists()) { it.mkdirs(); File(it, ".nomedia").createNewFile() }
    }

    private fun profileDir(profile: Profile): File =
        File(root(), profile.name.lowercase()).also { it.mkdirs() }

    private fun thumbDir(profile: Profile): File = File(profileDir(profile), "thumbs").also { it.mkdirs() }

    // ---------------------------------------------------------------- queries

    fun observe(profile: Profile, vararg types: ItemType): Flow<List<VaultItem>> =
        dao.observe(profile.name, types.first().name, types.last().name)

    suspend fun get(profile: Profile, id: Long): VaultItem? = dao.get(id, profile.name)

    // ---------------------------------------------------------------- import

    /**
     * Encrypts the content behind [uri] into the vault. With [asFile] the item is always a plain
     * file; otherwise the MIME type decides between photo / video / file.
     */
    suspend fun importUri(profile: Profile, uri: Uri, asFile: Boolean): VaultItem = withContext(Dispatchers.IO) {
        val name = queryName(uri)
        val mime = resolver.getType(uri) ?: "application/octet-stream"
        val type = when {
            asFile -> ItemType.FILE
            mime.startsWith("video/") -> ItemType.VIDEO
            mime.startsWith("image/") -> ItemType.PHOTO
            else -> ItemType.FILE
        }
        val target = File(profileDir(profile), UUID.randomUUID().toString() + ".vault")
        var thumbFile: File? = null
        try {
            val size = resolver.openInputStream(uri)?.use { crypto.encrypt(it, target) }
                ?: throw IOException("Cannot open $uri")
            var thumbName: String? = null
            if (type == ItemType.PHOTO || type == ItemType.VIDEO) {
                buildThumbnail(uri, type)?.let { bytes ->
                    thumbName = UUID.randomUUID().toString() + ".thumb"
                    thumbFile = File(thumbDir(profile), thumbName!!)
                    crypto.encryptBytes(bytes, thumbFile!!)
                }
            }
            val item = VaultItem(
                profile = profile, type = type, displayName = name, storedName = target.name,
                thumbName = thumbName, mimeType = mime, sizeBytes = size, createdAt = System.currentTimeMillis()
            )
            item.copy(id = dao.insert(item))
        } catch (e: Exception) {
            target.delete()
            thumbFile?.delete()
            throw e
        }
    }

    // ---------------------------------------------------------------- notes

    suspend fun saveNote(profile: Profile, existing: VaultItem?, title: String, body: String): VaultItem =
        withContext(Dispatchers.IO) {
            val bytes = body.toByteArray(Charsets.UTF_8)
            val stored = UUID.randomUUID().toString() + ".vault"
            crypto.encryptBytes(bytes, File(profileDir(profile), stored))
            val name = title.trim().ifBlank {
                body.lineSequence().firstOrNull().orEmpty().take(40).ifBlank { "Untitled" }
            }
            if (existing == null) {
                val item = VaultItem(
                    profile = profile, type = ItemType.NOTE, displayName = name, storedName = stored,
                    thumbName = null, mimeType = "text/plain", sizeBytes = bytes.size.toLong(),
                    createdAt = System.currentTimeMillis()
                )
                item.copy(id = dao.insert(item))
            } else {
                val updated = existing.copy(displayName = name, storedName = stored, sizeBytes = bytes.size.toLong())
                dao.update(updated)
                File(profileDir(profile), existing.storedName).delete()
                updated
            }
        }

    suspend fun readNote(item: VaultItem): String = String(readBytes(item), Charsets.UTF_8)

    // ---------------------------------------------------------------- read / export

    suspend fun readBytes(item: VaultItem): ByteArray = withContext(Dispatchers.IO) {
        crypto.decryptToBytes(File(profileDir(item.profile), item.storedName))
    }

    suspend fun thumbnailBytes(item: VaultItem): ByteArray? = withContext(Dispatchers.IO) {
        thumbCache.get(item.id)?.let { return@withContext it }
        val name = item.thumbName ?: return@withContext null
        try {
            crypto.decryptToBytes(File(thumbDir(item.profile), name)).also { thumbCache.put(item.id, it) }
        } catch (e: Exception) { null }
    }

    /** Videos need a seekable file for the player; the copy lives in cache and is wiped on exit/launch. */
    suspend fun decryptToCache(item: VaultItem): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, PLAYBACK_DIR).also { it.mkdirs() }
        val ext = item.displayName.substringAfterLast('.', "mp4")
        val out = File(dir, UUID.randomUUID().toString() + "." + ext)
        out.outputStream().use { crypto.decryptTo(File(profileDir(item.profile), item.storedName), it) }
        out
    }

    fun clearPlaybackCache() { File(context.cacheDir, PLAYBACK_DIR).deleteRecursively() }

    /** Writes a decrypted copy to a location the user picked. */
    suspend fun exportTo(item: VaultItem, target: Uri) = withContext(Dispatchers.IO) {
        val out = resolver.openOutputStream(target) ?: throw IOException("Cannot open destination")
        out.use { crypto.decryptTo(File(profileDir(item.profile), item.storedName), it) }
    }

    // ---------------------------------------------------------------- delete / wipe

    suspend fun delete(item: VaultItem) = withContext(Dispatchers.IO) {
        dao.delete(item)
        thumbCache.remove(item.id)
        File(profileDir(item.profile), item.storedName).delete()
        item.thumbName?.let { File(thumbDir(item.profile), it).delete() }
        Unit
    }

    /** Removes only one vault (used by "Destroy" inside the decoy vault). */
    suspend fun wipeProfile(profile: Profile) = withContext(Dispatchers.IO) {
        dao.deleteProfile(profile.name)
        profileDir(profile).deleteRecursively()
        Unit
    }

    /** Removes the database and every encrypted file. Keys are destroyed separately by AuthManager. */
    suspend fun wipeEverything() = withContext(Dispatchers.IO) {
        try { db.close() } catch (e: Exception) { /* ignore */ }
        thumbCache.evictAll()
        context.deleteDatabase(AppDatabase.NAME)
        File(context.filesDir, VAULT_ROOT).deleteRecursively()
        clearPlaybackCache()
    }

    // ---------------------------------------------------------------- helpers

    private fun queryName(uri: Uri): String {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (i >= 0) c.getString(i)?.let { return it }
            }
        }
        return uri.lastPathSegment ?: "file"
    }

    private fun buildThumbnail(uri: Uri, type: ItemType): ByteArray? {
        val bitmap = (try {
            if (type == ItemType.VIDEO) videoFrame(uri) else imageThumb(uri)
        } catch (e: Exception) { null }) ?: return null
        val scaled = scaleDown(bitmap)
        return ByteArrayOutputStream().use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 80, out)
            out.toByteArray()
        }
    }

    private fun imageThumb(uri: Uri): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= THUMB_SIZE && bounds.outHeight / (sample * 2) >= THUMB_SIZE) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
        val orientation = try {
            resolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (e: Exception) { ExifInterface.ORIENTATION_NORMAL }
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return bmp
        val m = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
    }

    private fun videoFrame(uri: Uri): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } finally {
            retriever.release()
        }
    }

    private fun scaleDown(src: Bitmap): Bitmap {
        val longest = maxOf(src.width, src.height)
        if (longest <= THUMB_SIZE) return src
        val s = THUMB_SIZE.toFloat() / longest
        return Bitmap.createScaledBitmap(
            src, (src.width * s).toInt().coerceAtLeast(1), (src.height * s).toInt().coerceAtLeast(1), true
        )
    }

    companion object {
        const val PLAYBACK_DIR = "playback"
        private const val VAULT_ROOT = "vault"
        private const val THUMB_SIZE = 320
    }
}
