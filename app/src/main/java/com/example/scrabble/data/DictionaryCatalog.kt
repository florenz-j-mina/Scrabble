package com.example.scrabble.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

object DictionaryCatalog {
    const val RAW_BASE_URL =
        "https://raw.githubusercontent.com/kamilmielnik/scrabble-dictionaries/master/"
    private const val README_URL = "${RAW_BASE_URL}README.md"
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 20_000

    private val linkRegex = Regex("""\[([^\]]+)]\(([^)]+)\)""")
    private val fileLinkRegex = Regex("""\[`?([^`\]]+)`?]\(([^)]+)\)""")

    suspend fun fetch(): List<RemoteDictionaryEntry> = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(README_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                error("Server returned HTTP $code")
            }
            val markdown = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val entries = parseReadmeMarkdown(markdown)
            if (entries.isEmpty()) {
                error("No dictionaries found in catalog")
            }
            entries
        } finally {
            connection?.disconnect()
        }
    }

    internal fun parseReadmeMarkdown(markdown: String): List<RemoteDictionaryEntry> {
        val results = mutableListOf<RemoteDictionaryEntry>()
        val seenPaths = HashSet<String>()
        var currentLanguage = ""
        var currentFolder = ""

        for (rawLine in markdown.lineSequence()) {
            val line = rawLine.trim()
            if (!line.startsWith('|') || !line.endsWith('|')) continue

            val cells = line
                .removePrefix("|")
                .removeSuffix("|")
                .split('|')
                .map { it.trim() }

            if (cells.size < 4) continue
            if (cells[0].equals("Language", ignoreCase = true)) continue
            if (cells.all { it.replace("-", "").replace(":", "").isBlank() }) continue

            if (cells[0].isNotEmpty()) {
                val langMatch = linkRegex.find(cells[0])
                if (langMatch != null) {
                    currentLanguage = langMatch.groupValues[1].trim()
                    currentFolder = langMatch.groupValues[2].trim().trim('/')
                } else {
                    currentLanguage = cells[0]
                    currentFolder = cells[0].lowercase()
                }
            }

            if (currentLanguage.isEmpty()) continue
            val dictName = cells[1].trim()
            if (dictName.isEmpty()) continue

            val fileMatch = fileLinkRegex.find(cells[2]) ?: continue
            val fileName = fileMatch.groupValues[1].trim()
            val relativePath = fileMatch.groupValues[2].trim().removePrefix("/")
            if (!relativePath.endsWith(".txt", ignoreCase = true)) continue
            if (!seenPaths.add(relativePath)) continue

            val wordsText = cells[3].replace(",", "").replace(" ", "")
            val wordCount = wordsText.toIntOrNull() ?: 0

            // Multi-million-word lists would likely run the phone out of memory
            if (wordCount > 1_000_000) continue

            val folder = relativePath.substringBefore('/', missingDelimiterValue = currentFolder)
            results.add(
                RemoteDictionaryEntry(
                    language = currentLanguage,
                    languageFolder = folder,
                    name = dictName,
                    fileName = fileName,
                    relativePath = relativePath,
                    wordCount = wordCount
                )
            )
        }

        return results
    }
}
