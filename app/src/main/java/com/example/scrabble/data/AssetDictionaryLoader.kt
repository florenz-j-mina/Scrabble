package com.example.scrabble.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.scrabble.game.Dictionary
import com.example.scrabble.game.WordListDictionary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object AssetDictionaryLoader {
    private const val CUSTOM_FILE_NAME = "custom_dictionary.txt"

    fun customFile(context: Context): File = File(context.filesDir, CUSTOM_FILE_NAME)

    fun hasCustomFile(context: Context): Boolean = customFile(context).let { it.exists() && it.length() > 0L }

    suspend fun load(
        context: Context,
        option: WordListOption = WordListOption.ENABLE
    ): Dictionary = withContext(Dispatchers.IO) {
        when (option) {
            WordListOption.CUSTOM -> {
                val file = customFile(context)
                if (file.exists() && file.length() > 0L) {
                    file.inputStream().use { WordListDictionary.fromInputStream(it) }
                } else {
                    context.assets.open(WordListOption.ENABLE.assetFile!!).use {
                        WordListDictionary.fromInputStream(it)
                    }
                }
            }
            WordListOption.ENABLE, WordListOption.COMMON -> {
                context.assets.open(option.assetFile!!).use {
                    WordListDictionary.fromInputStream(it)
                }
            }
        }
    }

    suspend fun importCustomFile(context: Context, uri: Uri): Pair<Dictionary, String> =
        withContext(Dispatchers.IO) {
            val displayName = queryDisplayName(context, uri) ?: "custom.txt"
            val target = customFile(context)
            val temp = File(context.filesDir, "$CUSTOM_FILE_NAME.tmp")
            context.contentResolver.openInputStream(uri)?.use { input ->
                temp.outputStream().use { output -> input.copyTo(output) }
            } ?: error("Unable to open selected file")

            val dictionary = temp.inputStream().use { WordListDictionary.fromInputStream(it) }
            if (dictionary.wordCount == 0) {
                temp.delete()
                error("No valid words found in file")
            }
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            dictionary to displayName
        }

    private fun queryDisplayName(context: Context, uri: Uri): String? =
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
}
