package com.example.scrabble.game

import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.util.Locale

interface Dictionary {
    fun isValid(word: String): Boolean
    val wordCount: Int
}

class WordListDictionary(rawWords: Collection<String>) : Dictionary {
    private val words: Set<String> = buildSet(rawWords.size) {
        for (raw in rawWords) {
            val normalized = raw.trim().uppercase(Locale.ROOT)
            if (normalized.length >= 2 && normalized.all { it in 'A'..'Z' }) {
                add(normalized)
            }
        }
    }

    override fun isValid(word: String): Boolean {
        val normalized = word.trim().uppercase(Locale.ROOT)
        return normalized in words
    }

    override val wordCount: Int
        get() = words.size

    companion object {
        fun fromInputStream(inputStream: InputStream): WordListDictionary {
            BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8)).use { reader ->
                val list = ArrayList<String>(180_000)
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isNotBlank()) list.add(line)
                }
                return WordListDictionary(list)
            }
        }

        fun fromLines(lines: Sequence<String>): WordListDictionary =
            WordListDictionary(lines.toList())
    }
}
