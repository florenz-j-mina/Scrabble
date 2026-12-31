package com.example.scrabble.data

import android.content.Context
import com.example.scrabble.game.Dictionary
import com.example.scrabble.game.WordListDictionary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object AssetDictionaryLoader {
    const val DEFAULT_ASSET_FILE = "enable1.txt"

    suspend fun load(
        context: Context,
        assetFileName: String = DEFAULT_ASSET_FILE
    ): Dictionary = withContext(Dispatchers.IO) {
        context.assets.open(assetFileName).use { stream ->
            WordListDictionary.fromInputStream(stream)
        }
    }
}
