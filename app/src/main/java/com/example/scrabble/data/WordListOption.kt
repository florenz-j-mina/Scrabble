package com.example.scrabble.data

enum class WordListOption(
    val id: String,
    val label: String,
    val assetFile: String,
    val relativePath: String
) {
    CSW24(
        id = "csw24",
        label = "CSW24",
        assetFile = "csw24.txt",
        relativePath = "english/csw24.txt"
    ),
    NWL2023(
        id = "nwl2023",
        label = "NWL2023",
        assetFile = "nwl2023.txt",
        relativePath = "english/nwl2023.txt"
    );

    val downloadUrl: String
        get() = "${DictionaryCatalog.RAW_BASE_URL}$relativePath"

    companion object {
        fun fromId(id: String?): WordListOption =
            entries.firstOrNull { it.id == id } ?: CSW24

        fun fromRelativePath(path: String): WordListOption? =
            entries.firstOrNull { it.relativePath.equals(path.trim().removePrefix("/"), ignoreCase = true) }
    }
}

enum class WordListSource {
    REMOTE,
    LOCAL
}

data class RemoteDictionaryEntry(
    val language: String,
    val languageFolder: String,
    val name: String,
    val fileName: String,
    val relativePath: String,
    val wordCount: Int
) {
    val downloadUrl: String
        get() = "${DictionaryCatalog.RAW_BASE_URL}$relativePath"

    val isEnglish: Boolean
        get() = language.equals("English", ignoreCase = true) ||
            languageFolder.equals("english", ignoreCase = true)
}

data class ActiveCustomWordList(
    val source: WordListSource,
    val name: String,
    val fileName: String,
    val relativePath: String? = null,
    val language: String? = null
)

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
    val customWordList: ActiveCustomWordList? = null,
    val boardColorStyle: BoardColorStyle = BoardColorStyle.MATERIAL_3,
    val hapticsEnabled: Boolean = true,
    val dynamicColor: Boolean = true
) {
    val isLocalCustomActive: Boolean
        get() = customWordList?.source == WordListSource.LOCAL

    val isRemoteCustomActive: Boolean
        get() = customWordList?.source == WordListSource.REMOTE
}
