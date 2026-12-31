package com.example.scrabble.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

object SettingsStore {
    private const val FILE_NAME = "settings.json"

    suspend fun load(context: Context): AppSettings = withContext(Dispatchers.IO) {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return@withContext AppSettings()
        runCatching {
            val json = JSONObject(file.readText())
            val option = WordListOption.fromId(json.optString("wordList"))
            val customName = json.optString("customWordListName").takeIf { it.isNotBlank() }
            val effectiveOption = if (option == WordListOption.CUSTOM && !AssetDictionaryLoader.hasCustomFile(context)) {
                WordListOption.ENABLE
            } else {
                option
            }
            AppSettings(
                wordList = effectiveOption,
                customWordListName = customName,
                hapticsEnabled = json.optBoolean("hapticsEnabled", true),
                dynamicColor = json.optBoolean("dynamicColor", true)
            )
        }.getOrDefault(AppSettings())
    }

    suspend fun save(context: Context, settings: AppSettings) = withContext(Dispatchers.IO) {
        val json = JSONObject().apply {
            put("wordList", settings.wordList.id)
            if (settings.customWordListName != null) {
                put("customWordListName", settings.customWordListName)
            }
            put("hapticsEnabled", settings.hapticsEnabled)
            put("dynamicColor", settings.dynamicColor)
        }
        val target = File(context.filesDir, FILE_NAME)
        val temp = File(context.filesDir, "$FILE_NAME.tmp")
        temp.writeText(json.toString())
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
    }
}
