package com.example.scrabble.data

enum class WordListOption(
    val id: String,
    val label: String,
    val assetFile: String,
    val downloadUrl: String
) {
    CSW24(
        id = "csw24",
        label = "CSW24",
        assetFile = "csw24.txt",
        downloadUrl = "https://raw.githubusercontent.com/kamilmielnik/scrabble-dictionaries/master/english/csw24.txt"
    ),
    NWL2023(
        id = "nwl2023",
        label = "NWL2023",
        assetFile = "nwl2023.txt",
        downloadUrl = "https://raw.githubusercontent.com/kamilmielnik/scrabble-dictionaries/master/english/nwl2023.txt"
    );

    companion object {
        fun fromId(id: String?): WordListOption =
            entries.firstOrNull { it.id == id } ?: CSW24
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
    val wordList: WordListOption = WordListOption.CSW24,
    val boardColorStyle: BoardColorStyle = BoardColorStyle.MATERIAL_3,
    val hapticsEnabled: Boolean = true,
    val dynamicColor: Boolean = true
)
