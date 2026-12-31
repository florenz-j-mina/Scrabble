package com.example.scrabble.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MoveValidatorTest {
    private val dict: Dictionary = WordListDictionary(
        listOf("CAT", "CATS", "CAR", "CART", "AT", "TO", "ON", "NO", "QUIZ", "HELLO", "OX", "AX", "EX", "QI", "ZA")
    )

    private fun tile(id: Int, letter: Char?, pts: Int = letter?.let(TileBag::pointValue) ?: 0) =
        Tile(id = id, letter = letter, points = pts)

    @Test
    fun firstMoveMustCoverCenter() {
        val draft = listOf(
            PlacedTile(Position(0, 0), tile(1, 'C')),
            PlacedTile(Position(0, 1), tile(2, 'A')),
            PlacedTile(Position(0, 2), tile(3, 'T'))
        )
        val result = MoveValidator.validateAndScore(emptyMap(), draft, dict)
        assertTrue(result is MoveResult.Invalid)
        assertTrue((result as MoveResult.Invalid).reason.contains("center", ignoreCase = true))
    }

    @Test
    fun firstMoveSingleLetterRejected() {
        val draft = listOf(PlacedTile(Position(7, 7), tile(1, 'A')))
        val result = MoveValidator.validateAndScore(emptyMap(), draft, dict)
        assertTrue(result is MoveResult.Invalid)
    }

    @Test
    fun diagonalPlacementRejected() {
        val draft = listOf(
            PlacedTile(Position(7, 7), tile(1, 'C')),
            PlacedTile(Position(8, 8), tile(2, 'A'))
        )
        val result = MoveValidator.validateAndScore(emptyMap(), draft, dict)
        assertTrue(result is MoveResult.Invalid)
    }

    @Test
    fun gapBetweenPlacedTilesRejected() {
        val draft = listOf(
            PlacedTile(Position(7, 7), tile(1, 'C')),
            PlacedTile(Position(7, 9), tile(2, 'T'))
        )
        val result = MoveValidator.validateAndScore(emptyMap(), draft, dict)
        assertTrue(result is MoveResult.Invalid)
    }

    @Test
    fun bridgingExistingTileIsValid() {
        val board = mapOf(
            Position(7, 7) to PlacedTile(Position(7, 7), tile(1, 'A')),
            Position(7, 9) to PlacedTile(Position(7, 9), tile(2, 'T'))
        )
        val draft = listOf(
            PlacedTile(Position(7, 6), tile(3, 'C')),
            PlacedTile(Position(7, 8), tile(4, 'R'))
        )
        val result = MoveValidator.validateAndScore(board, draft, dict)
        assertTrue(result is MoveResult.Valid)
        val valid = result as MoveResult.Valid
        assertEquals(listOf("CART"), valid.words.map { it.word })
    }

    @Test
    fun disconnectedSubsequentMoveRejected() {
        val board = mapOf(
            Position(7, 7) to PlacedTile(Position(7, 7), tile(1, 'A')),
            Position(7, 8) to PlacedTile(Position(7, 8), tile(2, 'T'))
        )
        val draft = listOf(
            PlacedTile(Position(0, 0), tile(3, 'C')),
            PlacedTile(Position(0, 1), tile(4, 'A')),
            PlacedTile(Position(0, 2), tile(5, 'T'))
        )
        val result = MoveValidator.validateAndScore(board, draft, dict)
        assertTrue(result is MoveResult.Invalid)
    }

    @Test
    fun invalidCrossWordFailsMove() {
        val board = mapOf(
            Position(7, 7) to PlacedTile(Position(7, 7), tile(1, 'C')),
            Position(7, 8) to PlacedTile(Position(7, 8), tile(2, 'A')),
            Position(7, 9) to PlacedTile(Position(7, 9), tile(3, 'T'))
        )
        // Playing "AT" vertically starting at (6, 8) forms "CAT" horizontally untouched,
        // wait: let's place "O" at (6, 9) and "N" at (6, 10) -> "ON" horizontal, "OT" vertical (invalid!)
        val draft = listOf(
            PlacedTile(Position(6, 9), tile(4, 'O')),
            PlacedTile(Position(6, 10), tile(5, 'N'))
        )
        val result = MoveValidator.validateAndScore(board, draft, dict)
        assertTrue(result is MoveResult.Invalid)
        assertTrue((result as MoveResult.Invalid).reason.contains("OT"))
    }

    @Test
    fun unassignedBlankRejectedAndAssignedBlankAccepted() {
        val unassigned = listOf(
            PlacedTile(Position(7, 7), tile(1, null)),
            PlacedTile(Position(7, 8), tile(2, 'A')),
            PlacedTile(Position(7, 9), tile(3, 'T'))
        )
        assertTrue(MoveValidator.validateAndScore(emptyMap(), unassigned, dict) is MoveResult.Invalid)

        val assigned = listOf(
            PlacedTile(Position(7, 7), tile(1, null), assignedLetter = 'C'),
            PlacedTile(Position(7, 8), tile(2, 'A')),
            PlacedTile(Position(7, 9), tile(3, 'T'))
        )
        val result = MoveValidator.validateAndScore(emptyMap(), assigned, dict)
        assertTrue(result is MoveResult.Valid)
        assertEquals("CAT", (result as MoveResult.Valid).words.first().word)
    }

    @Test
    fun invalidDictionaryWordRejected() {
        val draft = listOf(
            PlacedTile(Position(7, 7), tile(1, 'Z')),
            PlacedTile(Position(7, 8), tile(2, 'Z'))
        )
        val result = MoveValidator.validateAndScore(emptyMap(), draft, dict)
        assertTrue(result is MoveResult.Invalid)
        assertTrue((result as MoveResult.Invalid).reason.contains("ZZ"))
    }
}
