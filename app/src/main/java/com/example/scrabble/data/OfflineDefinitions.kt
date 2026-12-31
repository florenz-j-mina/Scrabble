package com.example.scrabble.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Arrays
import java.util.Locale
import java.util.zip.GZIPInputStream

object OfflineDefinitions {
    private const val ASSET_FILE = "definitions.tsv.gz"
    private val loadMutex = Mutex()

    @Volatile
    private var loadedKeys: Array<String>? = null

    @Volatile
    private var loadedValues: Array<String>? = null

    suspend fun lookup(context: Context, word: String): List<String> = withContext(Dispatchers.IO) {
        ensureLoaded(context)
        val keys = loadedKeys ?: return@withContext emptyList()
        val values = loadedValues ?: return@withContext emptyList()
        val target = word.trim().uppercase(Locale.ROOT)
        val index = Arrays.binarySearch(keys, target)
        if (index < 0) return@withContext emptyList()
        values[index]
            .split(" | ")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    private suspend fun ensureLoaded(context: Context) {
        if (loadedKeys != null) return
        loadMutex.withLock {
            if (loadedKeys != null) return@withLock
            val keysList = ArrayList<String>(210_000)
            val valuesList = ArrayList<String>(210_000)
            runCatching {
                context.assets.open(ASSET_FILE).use { raw ->
                    GZIPInputStream(raw).use { gz ->
                        BufferedReader(InputStreamReader(gz, Charsets.UTF_8)).use { reader ->
                            while (true) {
                                val line = reader.readLine() ?: break
                                val tab = line.indexOf('\t')
                                if (tab <= 0 || tab >= line.lastIndex) continue
                                keysList.add(line.substring(0, tab))
                                valuesList.add(line.substring(tab + 1))
                            }
                        }
                    }
                }
            }
            loadedKeys = keysList.toTypedArray()
            loadedValues = valuesList.toTypedArray()
        }
    }
}
