package com.example.scrabble.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ScoreCalculatorAndEngineTest {
    private val dict: Dictionary = WordListDictionary(
        listOf("QUIZ", "CAT", "CATS", "AT", "AX", "OX", "ON", "NO", "QI", "ZA", "ABCDEFG", "HELLOS", "CART", "CAR", "TO", "IN", "IT", "IS")
    )

    private fun tile(id: Int, letter: Char?, pts: Int = letter?.let(TileBag::pointValue) ?: 0) =
        Tile(id = id, letter = letter, points = pts)

    @Test
    fun tileBagHasStandard100TilesAnd2Blanks() {
        val bag = TileBag.standardUnshuffled()
        assertEquals(100, bag.size)
        assertEquals(2, bag.count { it.isBlank })
        assertEquals(12, bag.count { it.letter == 'E' })
        assertEquals(9, bag.count { it.letter == 'A' })
        assertEquals(1, bag.count { it.letter == 'Q' })
        assertEquals(10, bag.first { it.letter == 'Z' }.points)
        assertEquals(0, bag.first { it.isBlank }.points)
    }

    @Test
    fun boardLayoutHasStandardPremiumCountsAndSymmetry() {
        var tw = 0
        var dw = 0
        var tl = 0
        var dl = 0
        var center = 0
        for (r in 0 until BoardLayout.SIZE) {
            for (c in 0 until BoardLayout.SIZE) {
                val p = BoardLayout.premiumAt(r, c)
                assertEquals(p, BoardLayout.premiumAt(BoardLayout.SIZE - 1 - r, c))
                assertEquals(p, BoardLayout.premiumAt(r, BoardLayout.SIZE - 1 - c))
                when (p) {
                    PremiumType.TW -> tw++
                    PremiumType.DW -> dw++
                    PremiumType.TL -> tl++
                    PremiumType.DL -> dl++
                    PremiumType.CENTER -> center++
                    PremiumType.NONE -> Unit
                }
            }
        }
        assertEquals(8, tw)
        assertEquals(16, dw)
        assertEquals(1, center)
        assertEquals(12, tl)
        assertEquals(24, dl)
    }

    @Test
    fun firstMoveCenterAppliesDoubleWord() {
        // QUIZ placed at (7,7)..(7,10): Q=10, U=1, I=1, Z=10 -> 22 * 2 (center DW) = 44
        val draft = listOf(
            PlacedTile(Position(7, 7), tile(1, 'Q')),
            PlacedTile(Position(7, 8), tile(2, 'U')),
            PlacedTile(Position(7, 9), tile(3, 'I')),
            PlacedTile(Position(7, 10), tile(4, 'Z'))
        )
        val result = MoveValidator.validateAndScore(emptyMap(), draft, dict) as MoveResult.Valid
        assertEquals(44, result.totalScore)
    }

    @Test
    fun blankScoresZeroEvenOnTripleLetterButStillGetsWordMultiplier() {
        // Place "ZA" at (0,0) TW and (0,1) with blank acting as Z -> (0 + 1) * 3 = 3
        val board = mapOf(
            Position(0, 2) to PlacedTile(Position(0, 2), tile(10, 'Z'))
        )
        val draft = listOf(
            PlacedTile(Position(0, 0), tile(1, null), assignedLetter = 'Z'),
            PlacedTile(Position(0, 1), tile(2, 'A'))
        )
        // Wait: Z at (0,2) forms ZAZ which isn't in dict; test directly with ScoreCalculator!
        val combined = mapOf(
            Position(0, 0) to PlacedTile(Position(0, 0), tile(1, null), assignedLetter = 'Z'), // TW, blank=0
            Position(0, 1) to PlacedTile(Position(0, 1), tile(2, 'A')),                          // 1
            Position(1, 5) to PlacedTile(Position(1, 5), tile(3, null), assignedLetter = 'Z')  // TL, blank=0
        )
        val score = ScoreCalculator.scoreWord(
            positions = listOf(Position(0, 0), Position(0, 1)),
            combinedBoard = combined,
            newlyPlacedPositions = setOf(Position(0, 0), Position(0, 1))
        )
        assertEquals(3, score)

        val tlBlankScore = ScoreCalculator.scoreWord(
            positions = listOf(Position(1, 5)),
            combinedBoard = combined,
            newlyPlacedPositions = setOf(Position(1, 5))
        )
        assertEquals(0, tlBlankScore)
        assertTrue(board.isNotEmpty())
    }

    @Test
    fun existingPremiumSquareDoesNotRetrigger() {
        // Existing Q on center (7,7) DW, U at (7,8), I at (7,9), Z at (7,10).
        // New tile S placed at (7,11) (DL = 1 * 2 = 2) extending to... wait: test "CAT" -> "CATS"
        val board = mapOf(
            Position(7, 7) to PlacedTile(Position(7, 7), tile(1, 'C')), // Center DW already used
            Position(7, 8) to PlacedTile(Position(7, 8), tile(2, 'A')),
            Position(7, 9) to PlacedTile(Position(7, 9), tile(3, 'T'))
        )
        val draft = listOf(
            PlacedTile(Position(7, 10), tile(4, 'S'))
        )
        val result = MoveValidator.validateAndScore(board, draft, dict) as MoveResult.Valid
        // C(3) + A(1) + T(1) + S(1) = 6 (NOT doubled!)
        assertEquals(6, result.totalScore)
    }

    @Test
    fun crossWordSharesNewlyPlacedWordMultiplier() {
        // Board has 'C' at (1,0), 'A' at (1,1). Player places 'T' at (1,2)... let's use TW at (0,0):
        // Existing board: 'A' at (0,1), 'A' at (1,0).
        // Player places single tile 'Z' at (0,0) (TW):
        // Forms "ZA" horizontal: (10 + 1) * 3 = 33
        // Forms "ZA" vertical:   (10 + 1) * 3 = 33
        // Total = 66
        val board = mapOf(
            Position(0, 1) to PlacedTile(Position(0, 1), tile(1, 'A')),
            Position(1, 0) to PlacedTile(Position(1, 0), tile(2, 'A'))
        )
        val draft = listOf(PlacedTile(Position(0, 0), tile(3, 'Z')))
        val result = MoveValidator.validateAndScore(board, draft, dict) as MoveResult.Valid
        assertEquals(2, result.words.size)
        assertEquals(66, result.totalScore)
    }

    @Test
    fun bingoAddsFiftyPoints() {
        // 7 tiles placed starting at (7,7) covering center DW and (7,11) DL:
        // A(1)+B(3)+C(3)+D(2)+E(1)*2(DL at 7,11)+F(4)+G(2) = 17, *2 (center DW) = 34 + 50 bingo = 84
        val letters = "ABCDEFG"
        val draft = letters.mapIndexed { idx, ch ->
            PlacedTile(Position(7, 7 + idx), tile(idx, ch))
        }
        val result = MoveValidator.validateAndScore(emptyMap(), draft, dict) as MoveResult.Valid
        assertTrue(result.isBingo)
        assertEquals(84, result.totalScore)
    }

    @Test
    fun sixConsecutivePassesEndsGameAndSubtractsRacks() {
        val initial = ScrabbleEngine.newGame("Alice", "Bob", Random(42))
        val aliceRackSum = initial.players[0].rack.sumOf { it.points }
        val bobRackSum = initial.players[1].rack.sumOf { it.points }

        var state = initial
        repeat(5) {
            state = ScrabbleEngine.passTurn(state)
            assertEquals(TurnPhase.PASS_PHONE, state.phase)
        }
        state = ScrabbleEngine.passTurn(state)
        assertEquals(TurnPhase.GAME_OVER, state.phase)
        assertEquals(-aliceRackSum, state.players[0].score)
        assertEquals(-bobRackSum, state.players[1].score)
    }

    @Test
    fun swapRequiresAtLeastSevenTilesInBagAndCountsAsScoreless() {
        val initial = ScrabbleEngine.newGame("Alice", "Bob", Random(7))
        val toSwapIds = setOf(initial.activePlayer.rack[0].id, initial.activePlayer.rack[1].id)

        val swapped = ScrabbleEngine.swapTiles(initial, toSwapIds, Random(99)).getOrThrow()
        assertEquals(1, swapped.consecutiveScorelessTurns)
        assertEquals(initial.bag.size, swapped.bag.size)
        assertEquals(TurnPhase.PASS_PHONE, swapped.phase)
        // New tiles drawn cannot include the swapped tile IDs
        val aliceNewRackIds = swapped.players[0].rack.map { it.id }.toSet()
        assertFalse(toSwapIds.any { it in aliceNewRackIds })

        // With fewer than 7 tiles in bag, swap must fail
        val lowBag = initial.copy(bag = initial.bag.take(6))
        assertTrue(ScrabbleEngine.swapTiles(lowBag, toSwapIds).isFailure)
    }

    @Test
    fun goingOutAwardsOpponentRackPointsAndSubtractsFromOpponent() {
        val p1 = PlayerState(
            name = "Alice",
            rack = listOf(tile(1, 'C'), tile(2, 'A'), tile(3, 'T')),
            score = 10
        )
        val p2 = PlayerState(
            name = "Bob",
            rack = listOf(tile(4, 'Q'), tile(5, 'Z')), // 20 pts
            score = 30
        )
        val state = GameState(
            board = emptyMap(),
            bag = emptyList(),
            players = listOf(p1, p2),
            activePlayerIndex = 0,
            phase = TurnPhase.PLAYING
        )
        val draft = listOf(
            PlacedTile(Position(7, 7), p1.rack[0]),
            PlacedTile(Position(7, 8), p1.rack[1]),
            PlacedTile(Position(7, 9), p1.rack[2])
        )
        val (endState, result) = ScrabbleEngine.playMove(state, draft, dict)
        assertTrue(result is MoveResult.Valid)
        // CAT at (7,7)..(7,9): (3 + 1 + 1) * 2 = 10
        assertEquals(TurnPhase.GAME_OVER, endState.phase)
        assertEquals(10 + 10 + 20, endState.players[0].score)
        assertEquals(30 - 20, endState.players[1].score)
    }
}
