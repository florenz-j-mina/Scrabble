package com.example.scrabble.data

import android.content.Context
import com.example.scrabble.game.Dictionary
import com.example.scrabble.game.WordListDictionary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object AssetDictionaryLoader {
    private const val DICT_DIR = "dictionaries"
    private const val MIN_VALID_WORD_COUNT = 10_000
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 30_000

    private fun downloadedFile(context: Context, option: WordListOption): File {
        val dir = File(context.filesDir, DICT_DIR)
        if (!dir.exists()) dir.mkdirs()
        return File(dir, option.assetFile)
    }

    suspend fun load(
        context: Context,
        option: WordListOption = WordListOption.CSW24
    ): Dictionary = withContext(Dispatchers.IO) {
        val localFile = downloadedFile(context, option)
        if (localFile.exists() && localFile.length() > 0L) {
            val cached = runCatching {
                localFile.inputStream().use { WordListDictionary.fromInputStream(it) }
            }.getOrNull()
            if (cached != null && cached.wordCount >= MIN_VALID_WORD_COUNT) {
                return@withContext cached
            }
            // Remove corrupted or incomplete downloaded file and fall back to bundled asset
            localFile.delete()
        }

        context.assets.open(option.assetFile).use { stream ->
            WordListDictionary.fromInputStream(stream)
        }
    }

    suspend fun updateFromNetwork(
        context: Context,
        option: WordListOption
    ): Dictionary = withContext(Dispatchers.IO) {
        val target = downloadedFile(context, option)
        val temp = File(target.parentFile, "${option.assetFile}.tmp")
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(option.downloadUrl).openConnection() as HttpURLConnection).apply {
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

            val dictionary = temp.inputStream().use { stream ->
                WordListDictionary.fromInputStream(stream)
            }
            if (dictionary.wordCount < MIN_VALID_WORD_COUNT) {
                error("Downloaded word list looks invalid")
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
}
