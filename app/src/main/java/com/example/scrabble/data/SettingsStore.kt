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
            AppSettings(
                wordList = WordListOption.fromId(json.optString("wordList")),
                boardColorStyle = BoardColorStyle.fromId(json.optString("boardColorStyle")),
                hapticsEnabled = json.optBoolean("hapticsEnabled", true),
                dynamicColor = json.optBoolean("dynamicColor", true)
            )
        }.getOrDefault(AppSettings())
    }

    suspend fun save(context: Context, settings: AppSettings) = withContext(Dispatchers.IO) {
        val json = JSONObject().apply {
            put("wordList", settings.wordList.id)
            put("boardColorStyle", settings.boardColorStyle.id)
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
