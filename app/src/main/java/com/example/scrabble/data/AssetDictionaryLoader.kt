package com.example.scrabble.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.scrabble.game.Dictionary
import com.example.scrabble.game.WordListDictionary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object AssetDictionaryLoader {
    private const val DICT_DIR = "dictionaries"
    private const val LOCAL_CUSTOM_FILE = "custom_local.txt"
    private const val MIN_BUNDLED_WORD_COUNT = 10_000
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 30_000

    private val unsafeFileChars = Regex("[^A-Za-z0-9._-]")

    private fun dictDir(context: Context): File =
        File(context.filesDir, DICT_DIR).apply { if (!exists()) mkdirs() }

    private fun bundledCacheFile(context: Context, option: WordListOption): File =
        File(dictDir(context), option.assetFile)

    private fun remoteCacheFile(context: Context, relativePath: String): File {
        val safeName = "remote_" + relativePath.replace('/', '_').replace(unsafeFileChars, "_")
        return File(dictDir(context), safeName)
    }

    private fun localCustomFile(context: Context): File =
        File(dictDir(context), LOCAL_CUSTOM_FILE)

    fun hasCustomFile(context: Context, custom: ActiveCustomWordList): Boolean {
        val file = when (custom.source) {
            WordListSource.LOCAL -> localCustomFile(context)
            WordListSource.REMOTE -> custom.relativePath?.let { remoteCacheFile(context, it) } ?: return false
        }
        return file.exists() && file.length() > 0L
    }

    suspend fun loadBundled(
        context: Context,
        option: WordListOption = WordListOption.CSW24
    ): Dictionary = withContext(Dispatchers.IO) {
        val localFile = bundledCacheFile(context, option)
        if (localFile.exists() && localFile.length() > 0L) {
            val cached = runCatching {
                localFile.inputStream().use { WordListDictionary.fromInputStream(it) }
            }.getOrNull()
            if (cached != null && cached.wordCount >= MIN_BUNDLED_WORD_COUNT) {
                return@withContext cached
            }
            localFile.delete()
        }
        context.assets.open(option.assetFile).use { stream ->
            WordListDictionary.fromInputStream(stream)
        }
    }

    suspend fun loadCustom(
        context: Context,
        custom: ActiveCustomWordList
    ): Dictionary = withContext(Dispatchers.IO) {
        val file = when (custom.source) {
            WordListSource.LOCAL -> localCustomFile(context)
            WordListSource.REMOTE -> custom.relativePath?.let { remoteCacheFile(context, it) }
                ?: error("Missing dictionary path")
        }
        if (!file.exists() || file.length() == 0L) {
            error("Saved word list file not found")
        }
        val dictionary = file.inputStream().use { WordListDictionary.fromInputStream(it) }
        if (dictionary.wordCount == 0) {
            error("No playable A–Z words found")
        }
        dictionary
    }

    suspend fun updateBundledFromNetwork(
        context: Context,
        option: WordListOption
    ): Dictionary = downloadToFile(
        url = option.downloadUrl,
        target = bundledCacheFile(context, option),
        minWordCount = MIN_BUNDLED_WORD_COUNT
    )

    suspend fun downloadRemoteDictionary(
        context: Context,
        relativePath: String
    ): Dictionary = downloadToFile(
        url = "${DictionaryCatalog.RAW_BASE_URL}$relativePath",
        target = remoteCacheFile(context, relativePath),
        minWordCount = 1
    )

    suspend fun importLocalFile(
        context: Context,
        uri: Uri
    ): Pair<Dictionary, String> = withContext(Dispatchers.IO) {
        val displayName = queryDisplayName(context, uri) ?: "custom.txt"
        val target = localCustomFile(context)
        val temp = File(target.parentFile, "$LOCAL_CUSTOM_FILE.tmp")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                temp.outputStream().use { output -> input.copyTo(output) }
            } ?: error("Unable to open selected file")

            val dictionary = temp.inputStream().use { WordListDictionary.fromInputStream(it) }
            if (dictionary.wordCount == 0) {
                error("No playable A–Z words found in file")
            }
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            dictionary to displayName
        } finally {
            if (temp.exists()) temp.delete()
        }
    }

    private suspend fun downloadToFile(
        url: String,
        target: File,
        minWordCount: Int
    ): Dictionary = withContext(Dispatchers.IO) {
        val temp = File(target.parentFile, "${target.name}.tmp")
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                error("Server returned HTTP $code")
            }
            connection.inputStream.use { input ->
                temp.outputStream().use { output -> input.copyTo(output) }
            }
            val dictionary = temp.inputStream().use { WordListDictionary.fromInputStream(it) }
            if (dictionary.wordCount < minWordCount) {
                error(
                    if (minWordCount <= 1) "No playable A–Z words found in this dictionary"
                    else "Downloaded word list looks invalid"
                )
            }
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            dictionary
        } finally {
            connection?.disconnect()
            if (temp.exists()) temp.delete()
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? =
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()

    suspend fun getSavedRelativePaths(
        context: Context,
        entries: List<RemoteDictionaryEntry>
    ): Set<String> = withContext(Dispatchers.IO) {
        buildSet {
            for (entry in entries) {
                val bundledOpt = WordListOption.fromRelativePath(entry.relativePath)
                val file = if (bundledOpt != null) {
                    bundledCacheFile(context, bundledOpt)
                } else {
                    remoteCacheFile(context, entry.relativePath)
                }
                if (file.exists() && file.length() > 0L) {
                    add(entry.relativePath)
                }
            }
        }
    }
}
