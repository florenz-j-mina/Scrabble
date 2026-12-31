package com.example.scrabble.data

enum class WordListOption(
    val id: String,
    val label: String,
    val assetFile: String
) {
    ENABLE(id = "enable", label = "ENABLE", assetFile = "enable1.txt");

    companion object {
        fun fromId(id: String?): WordListOption =
            entries.firstOrNull { it.id == id } ?: ENABLE
    }
}

enum class BoardColorStyle(
    val id: String,
    val label: String
) {
    MATERIAL_3(id = "material3", label = "Material 3"),
    CLASSIC(id = "classic", label = "Classic");

    companion object {
        fun fromId(id: String?): BoardColorStyle =
            entries.firstOrNull { it.id == id } ?: MATERIAL_3
    }
}

data class AppSettings(
    val wordList: WordListOption = WordListOption.ENABLE,
    val boardColorStyle: BoardColorStyle = BoardColorStyle.MATERIAL_3,
    val hapticsEnabled: Boolean = true,
    val dynamicColor: Boolean = true
)
