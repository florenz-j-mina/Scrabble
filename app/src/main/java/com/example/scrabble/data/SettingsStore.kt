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
            val custom = json.optJSONObject("customWordList")?.let { obj ->
                val source = runCatching {
                    WordListSource.valueOf(obj.getString("source"))
                }.getOrNull() ?: return@let null
                val name = obj.optString("name").takeIf { it.isNotBlank() } ?: return@let null
                val fileName = obj.optString("fileName").takeIf { it.isNotBlank() } ?: return@let null
                val relativePath = obj.optString("relativePath").takeIf { it.isNotBlank() }
                val language = obj.optString("language").takeIf { it.isNotBlank() }
                ActiveCustomWordList(
                    source = source,
                    name = name,
                    fileName = fileName,
                    relativePath = relativePath,
                    language = language
                )
            }
            AppSettings(
                wordList = WordListOption.fromId(json.optString("wordList")),
                customWordList = custom,
                boardColorStyle = BoardColorStyle.fromId(json.optString("boardColorStyle")),
                hapticsEnabled = json.optBoolean("hapticsEnabled", true),
                dynamicColor = json.optBoolean("dynamicColor", true)
            )
        }.getOrDefault(AppSettings())
    }

    suspend fun save(context: Context, settings: AppSettings) = withContext(Dispatchers.IO) {
        val json = JSONObject().apply {
            put("wordList", settings.wordList.id)
            settings.customWordList?.let { custom ->
                put(
                    "customWordList",
                    JSONObject().apply {
                        put("source", custom.source.name)
                        put("name", custom.name)
                        put("fileName", custom.fileName)
                        if (custom.relativePath != null) put("relativePath", custom.relativePath)
                        if (custom.language != null) put("language", custom.language)
                    }
                )
            }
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
