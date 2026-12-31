package com.example.scrabble.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class GameHistoryRecord(
    val id: Long,
    val timestampMillis: Long,
    val player1Name: String,
    val player1Score: Int,
    val player2Name: String,
    val player2Score: Int,
    val winnerLabel: String,
    val bestWord: String?,
    val bestWordScore: Int?,
    val bestWordPlayer: String?
)

object GameHistoryStore {
    private const val FILE_NAME = "history.json"
    private const val MAX_RECORDS = 50

    suspend fun load(context: Context): List<GameHistoryRecord> = withContext(Dispatchers.IO) {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return@withContext emptyList()
        runCatching {
            val arr = JSONArray(file.readText())
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                GameHistoryRecord(
                    id = obj.getLong("id"),
                    timestampMillis = obj.getLong("timestampMillis"),
                    player1Name = obj.getString("player1Name"),
                    player1Score = obj.getInt("player1Score"),
                    player2Name = obj.getString("player2Name"),
                    player2Score = obj.getInt("player2Score"),
                    winnerLabel = obj.getString("winnerLabel"),
                    bestWord = obj.optString("bestWord").takeIf { it.isNotBlank() },
                    bestWordScore = if (obj.has("bestWordScore")) obj.getInt("bestWordScore") else null,
                    bestWordPlayer = obj.optString("bestWordPlayer").takeIf { it.isNotBlank() }
                )
            }
        }.getOrDefault(emptyList())
    }

    suspend fun add(context: Context, record: GameHistoryRecord): List<GameHistoryRecord> =
        withContext(Dispatchers.IO) {
            val updated = (listOf(record) + load(context)).take(MAX_RECORDS)
            save(context, updated)
            updated
        }

    suspend fun clear(context: Context) = withContext(Dispatchers.IO) {
        runCatching {
            File(context.filesDir, FILE_NAME).delete()
        }
    }

    private fun save(context: Context, records: List<GameHistoryRecord>) {
        val arr = JSONArray()
        for (rec in records) {
            arr.put(
                JSONObject().apply {
                    put("id", rec.id)
                    put("timestampMillis", rec.timestampMillis)
                    put("player1Name", rec.player1Name)
                    put("player1Score", rec.player1Score)
                    put("player2Name", rec.player2Name)
                    put("player2Score", rec.player2Score)
                    put("winnerLabel", rec.winnerLabel)
                    if (rec.bestWord != null) put("bestWord", rec.bestWord)
                    if (rec.bestWordScore != null) put("bestWordScore", rec.bestWordScore)
                    if (rec.bestWordPlayer != null) put("bestWordPlayer", rec.bestWordPlayer)
                }
            )
        }
        val target = File(context.filesDir, FILE_NAME)
        val temp = File(context.filesDir, "$FILE_NAME.tmp")
        temp.writeText(arr.toString())
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
    }
}
