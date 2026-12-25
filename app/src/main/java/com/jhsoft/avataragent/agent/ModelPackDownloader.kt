package com.jhsoft.avataragent.agent

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Downloads on-demand character model packs (GitHub Release assets) into
 * internal storage. The base APK ships only the bundled Juanita model;
 * every other character is fetched once, verified by size + SHA-256, and
 * then works fully offline. Partial downloads (.tmp) can be resumed.
 */
class ModelPackManager(context: Context) {

    val packsDir: File = File(context.filesDir, "model_packs").apply { mkdirs() }

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    fun packFile(character: AvatarCharacter): File? =
        character.pack?.let { File(packsDir, it.fileName) }

    /** Bundled characters (no pack) always count as available. */
    fun isDownloaded(character: AvatarCharacter): Boolean {
        val pack = character.pack ?: return true
        val f = packFile(character) ?: return false
        return f.exists() && (pack.sizeBytes <= 0L || f.length() == pack.sizeBytes)
    }

    fun downloadedCharacters(): List<AvatarCharacter> =
        AvatarCatalog.characters.filter { isDownloaded(it) }

    fun missingCharacters(): List<AvatarCharacter> =
        AvatarCatalog.characters.filter { !isDownloaded(it) }

    fun missingBytes(): Long = missingCharacters().sumOf { it.pack?.sizeBytes ?: 0L }

    /** First-run setup only requires the SECOND character (Neela).
     *  EXPERIMENTAL packs are optional and fetched later from Settings. */
    fun requiredCharacters(): List<AvatarCharacter> =
        AvatarCatalog.characters.filter { it.category == CharacterCategory.SECOND }

    fun requiredMissing(): List<AvatarCharacter> =
        requiredCharacters().filter { !isDownloaded(it) }

    fun delete(character: AvatarCharacter) {
        packFile(character)?.delete()
        character.pack?.let { File(packsDir, it.fileName + TMP_SUFFIX).delete() }
        Unit
    }

    /**
     * Downloads [character]'s pack with resume support.
     * [onProgress] receives 0f..1f for this file. Returns true only when the
     * file is complete and its SHA-256 matches the catalog value.
     */
    suspend fun download(
        character: AvatarCharacter,
        onProgress: (Float) -> Unit = {}
    ): Boolean = withContext(Dispatchers.IO) {
        val pack = character.pack ?: return@withContext true
        if (isDownloaded(character)) return@withContext true
        val target = File(packsDir, pack.fileName)
        val tmp = File(packsDir, pack.fileName + TMP_SUFFIX)
        var downloaded = if (tmp.exists()) tmp.length() else 0L
        if (pack.sizeBytes > 0 && downloaded >= pack.sizeBytes) downloaded = 0L

        val request = Request.Builder()
            .url(pack.url)
            .apply { if (downloaded > 0L) header("Range", "bytes=$downloaded-") }
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful && response.code != 206) {
                    Log.e(TAG, "download ${pack.fileName} failed: HTTP ${response.code}")
                    return@withContext false
                }
                val body = response.body ?: return@withContext false
                val append = response.code == 206 && downloaded > 0L
                if (!append) downloaded = 0L
                val total = if (append) {
                    pack.sizeBytes.takeIf { it > 0L } ?: (downloaded + body.contentLength())
                } else {
                    body.contentLength().takeIf { it > 0L } ?: pack.sizeBytes
                }
                body.byteStream().use { input ->
                    FileOutputStream(tmp, append).use { out ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            out.write(buffer, 0, read)
                            downloaded += read
                            if (total > 0L) onProgress((downloaded.toFloat() / total).coerceIn(0f, 1f))
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "download ${pack.fileName} failed", e)
            return@withContext false
        }

        if (pack.sizeBytes > 0L && tmp.length() != pack.sizeBytes) {
            Log.e(TAG, "download ${pack.fileName} size mismatch: ${tmp.length()} != ${pack.sizeBytes}")
            return@withContext false
        }
        if (pack.sha256.isNotBlank() && !sha256(tmp).equals(pack.sha256, ignoreCase = true)) {
            Log.e(TAG, "download ${pack.fileName} sha256 mismatch")
            tmp.delete()
            return@withContext false
        }
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
        onProgress(1f)
        true
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val TAG = "ModelPackManager"
        const val TMP_SUFFIX = ".tmp"
    }
}
