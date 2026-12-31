package com.example.scrabble.game

import kotlin.random.Random

object TileBag {
    private data class Spec(val letter: Char?, val points: Int, val count: Int)

    private val distribution = listOf(
        Spec('A', 1, 9),
        Spec('B', 3, 2),
        Spec('C', 3, 2),
        Spec('D', 2, 4),
        Spec('E', 1, 12),
        Spec('F', 4, 2),
        Spec('G', 2, 3),
        Spec('H', 4, 2),
        Spec('I', 1, 9),
        Spec('J', 8, 1),
        Spec('K', 5, 1),
        Spec('L', 1, 4),
        Spec('M', 3, 2),
        Spec('N', 1, 6),
        Spec('O', 1, 8),
        Spec('P', 3, 2),
        Spec('Q', 10, 1),
        Spec('R', 1, 6),
        Spec('S', 1, 4),
        Spec('T', 1, 6),
        Spec('U', 1, 4),
        Spec('V', 4, 2),
        Spec('W', 4, 2),
        Spec('X', 8, 1),
        Spec('Y', 4, 2),
        Spec('Z', 10, 1),
        Spec(null, 0, 2)
    )

    private val pointsMap: Map<Char, Int> = distribution
        .filter { it.letter != null }
        .associate { it.letter!! to it.points }

    fun pointValue(letter: Char): Int = pointsMap[letter.uppercaseChar()] ?: 0

    fun standardUnshuffled(): List<Tile> {
        val tiles = ArrayList<Tile>(100)
        var id = 0
        for (spec in distribution) {
            repeat(spec.count) {
                tiles.add(Tile(id = id++, letter = spec.letter, points = spec.points))
            }
        }
        return tiles
    }

    fun standard(random: Random = Random.Default): List<Tile> =
        standardUnshuffled().shuffled(random)
}
