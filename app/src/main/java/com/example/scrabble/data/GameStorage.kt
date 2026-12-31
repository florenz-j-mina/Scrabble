package com.example.scrabble.data

import android.content.Context
import com.example.scrabble.game.BestWordRecord
import com.example.scrabble.game.EndGameBreakdown
import com.example.scrabble.game.GameState
import com.example.scrabble.game.LastTurnSummary
import com.example.scrabble.game.MoveLogEntry
import com.example.scrabble.game.PlacedTile
import com.example.scrabble.game.PlayerState
import com.example.scrabble.game.Position
import com.example.scrabble.game.Tile
import com.example.scrabble.game.TurnPhase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class SavedGameData(
    val game: GameState,
    val draftPlacements: List<PlacedTile>
)

object GameStorage {
    private const val FILE_NAME = "saved_game.json"

    suspend fun save(context: Context, data: SavedGameData) = withContext(Dispatchers.IO) {
        runCatching {
            val json = encode(data)
            val target = File(context.filesDir, FILE_NAME)
            val temp = File(context.filesDir, "$FILE_NAME.tmp")
            temp.writeText(json.toString())
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
        }
    }

    suspend fun load(context: Context): SavedGameData? = withContext(Dispatchers.IO) {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return@withContext null
        runCatching {
            decode(JSONObject(file.readText()))
        }.getOrNull()
    }

    suspend fun clear(context: Context) = withContext(Dispatchers.IO) {
        runCatching {
            File(context.filesDir, FILE_NAME).delete()
        }
    }

    private fun encode(data: SavedGameData): JSONObject {
        val game = data.game
        return JSONObject().apply {
            put("activePlayerIndex", game.activePlayerIndex)
            put("phase", game.phase.name)
            put("consecutiveScorelessTurns", game.consecutiveScorelessTurns)
            put("board", JSONArray().apply {
                game.board.values.forEach { put(encodePlacedTile(it)) }
            })
            put("draft", JSONArray().apply {
                data.draftPlacements.forEach { put(encodePlacedTile(it)) }
            })
            put("bag", JSONArray().apply {
                game.bag.forEach { put(encodeTile(it)) }
            })
            put("players", JSONArray().apply {
                game.players.forEach { player ->
                    put(
                        JSONObject().apply {
                            put("name", player.name)
                            put("score", player.score)
                            put("rack", JSONArray().apply {
                                player.rack.forEach { put(encodeTile(it)) }
                            })
                        }
                    )
                }
            })
            put("moveLog", JSONArray().apply {
                game.moveLog.forEach { entry ->
                    put(
                        JSONObject().apply {
                            put("turn", entry.turnNumber)
                            put("player", entry.playerName)
                            put("action", entry.action)
                            put("points", entry.pointsEarned)
                            put("bingo", entry.isBingo)
                        }
                    )
                }
            })
            game.lastTurnSummary?.let { summary ->
                put(
                    "lastTurnSummary",
                    JSONObject().apply {
                        put("playerName", summary.playerName)
                        put("description", summary.description)
                        put("pointsEarned", summary.pointsEarned)
                        put("placedPositions", JSONArray().apply {
                            summary.placedPositions.forEach { pos ->
                                put(JSONObject().apply {
                                    put("r", pos.row)
                                    put("c", pos.col)
                                })
                            }
                        })
                    }
                )
            }
            game.bestWord?.let { best ->
                put(
                    "bestWord",
                    JSONObject().apply {
                        put("playerName", best.playerName)
                        put("word", best.word)
                        put("score", best.score)
                    }
                )
            }
            game.endGameBreakdown?.let { end ->
                put(
                    "endGameBreakdown",
                    JSONObject().apply {
                        put("reason", end.reason)
                        put("rackAdjustments", JSONArray(end.rackAdjustments))
                        put("winnerIndices", JSONArray(end.winnerIndices))
                    }
                )
            }
        }
    }

    private fun decode(json: JSONObject): SavedGameData {
        val boardArr = json.getJSONArray("board")
        val board = LinkedHashMap<Position, PlacedTile>(boardArr.length())
        for (i in 0 until boardArr.length()) {
            val pt = decodePlacedTile(boardArr.getJSONObject(i))
            board[pt.position] = pt
        }

        val draftArr = json.optJSONArray("draft") ?: JSONArray()
        val draft = ArrayList<PlacedTile>(draftArr.length())
        for (i in 0 until draftArr.length()) {
            draft.add(decodePlacedTile(draftArr.getJSONObject(i)))
        }

        val bagArr = json.getJSONArray("bag")
        val bag = ArrayList<Tile>(bagArr.length())
        for (i in 0 until bagArr.length()) {
            bag.add(decodeTile(bagArr.getJSONObject(i)))
        }

        val playersArr = json.getJSONArray("players")
        val players = ArrayList<PlayerState>(playersArr.length())
        for (i in 0 until playersArr.length()) {
            val pObj = playersArr.getJSONObject(i)
            val rackArr = pObj.getJSONArray("rack")
            val rack = ArrayList<Tile>(rackArr.length())
            for (j in 0 until rackArr.length()) {
                rack.add(decodeTile(rackArr.getJSONObject(j)))
            }
            players.add(
                PlayerState(
                    name = pObj.getString("name"),
                    rack = rack,
                    score = pObj.getInt("score")
                )
            )
        }

        val lastTurnSummary = json.optJSONObject("lastTurnSummary")?.let { obj ->
            val posArr = obj.optJSONArray("placedPositions") ?: JSONArray()
            val positions = LinkedHashSet<Position>(posArr.length())
            for (i in 0 until posArr.length()) {
                val p = posArr.getJSONObject(i)
                positions.add(Position(p.getInt("r"), p.getInt("c")))
            }
            LastTurnSummary(
                playerName = obj.getString("playerName"),
                description = obj.getString("description"),
                pointsEarned = obj.getInt("pointsEarned"),
                placedPositions = positions
            )
        }

        val bestWord = json.optJSONObject("bestWord")?.let { obj ->
            BestWordRecord(
                playerName = obj.getString("playerName"),
                word = obj.getString("word"),
                score = obj.getInt("score")
            )
        }

        val endGameBreakdown = json.optJSONObject("endGameBreakdown")?.let { obj ->
            val adjArr = obj.getJSONArray("rackAdjustments")
            val winArr = obj.getJSONArray("winnerIndices")
            EndGameBreakdown(
                reason = obj.getString("reason"),
                rackAdjustments = List(adjArr.length()) { adjArr.getInt(it) },
                winnerIndices = List(winArr.length()) { winArr.getInt(it) }
            )
        }

        val logArr = json.optJSONArray("moveLog") ?: JSONArray()
        val moveLog = ArrayList<MoveLogEntry>(logArr.length())
        for (i in 0 until logArr.length()) {
            val lObj = logArr.getJSONObject(i)
            moveLog.add(
                MoveLogEntry(
                    turnNumber = lObj.getInt("turn"),
                    playerName = lObj.getString("player"),
                    action = lObj.getString("action"),
                    pointsEarned = lObj.getInt("points"),
                    isBingo = lObj.optBoolean("bingo", false)
                )
            )
        }

        val phase = runCatching {
            TurnPhase.valueOf(json.getString("phase"))
        }.getOrDefault(TurnPhase.PLAYING)

        return SavedGameData(
            game = GameState(
                board = board,
                bag = bag,
                players = players,
                activePlayerIndex = json.getInt("activePlayerIndex"),
                phase = phase,
                consecutiveScorelessTurns = json.optInt("consecutiveScorelessTurns", 0),
                lastTurnSummary = lastTurnSummary,
                bestWord = bestWord,
                endGameBreakdown = endGameBreakdown,
                moveLog = moveLog
            ),
            draftPlacements = draft
        )
    }

    private fun encodeTile(tile: Tile): JSONObject = JSONObject().apply {
        put("id", tile.id)
        if (tile.letter != null) put("letter", tile.letter.toString())
        put("points", tile.points)
    }

    private fun decodeTile(obj: JSONObject): Tile {
        val letterStr = obj.optString("letter").takeIf { it.isNotEmpty() }
        return Tile(
            id = obj.getInt("id"),
            letter = letterStr?.firstOrNull(),
            points = obj.getInt("points")
        )
    }

    private fun encodePlacedTile(pt: PlacedTile): JSONObject = JSONObject().apply {
        put("r", pt.position.row)
        put("c", pt.position.col)
        put("tile", encodeTile(pt.tile))
        if (pt.assignedLetter != null) put("assigned", pt.assignedLetter.toString())
    }

    private fun decodePlacedTile(obj: JSONObject): PlacedTile {
        val assigned = obj.optString("assigned").takeIf { it.isNotEmpty() }?.firstOrNull()
        return PlacedTile(
            position = Position(obj.getInt("r"), obj.getInt("c")),
            tile = decodeTile(obj.getJSONObject("tile")),
            assignedLetter = assigned
        )
    }
}
