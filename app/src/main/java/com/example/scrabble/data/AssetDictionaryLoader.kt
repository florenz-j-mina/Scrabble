package com.example.scrabble.data

import android.content.Context
import com.example.scrabble.game.Dictionary
import com.example.scrabble.game.WordListDictionary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object AssetDictionaryLoader {
    suspend fun load(
        context: Context,
        option: WordListOption = WordListOption.ENABLE
    ): Dictionary = withContext(Dispatchers.IO) {
        context.assets.open(option.assetFile).use { stream ->
            WordListDictionary.fromInputStream(stream)
        }
    }
}
