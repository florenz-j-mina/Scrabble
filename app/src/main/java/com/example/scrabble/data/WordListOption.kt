package com.example.scrabble.data

enum class WordListOption(
    val id: String,
    val label: String,
    val assetFile: String?
) {
    ENABLE(id = "enable", label = "ENABLE", assetFile = "enable1.txt"),
    COMMON(id = "common", label = "Common", assetFile = "popular.txt"),
    CUSTOM(id = "custom", label = "Custom file", assetFile = null);

    companion object {
        fun fromId(id: String?): WordListOption =
            entries.firstOrNull { it.id == id } ?: ENABLE
    }
}

data class AppSettings(
    val wordList: WordListOption = WordListOption.ENABLE,
    val customWordListName: String? = null,
    val hapticsEnabled: Boolean = true,
    val dynamicColor: Boolean = true
)
