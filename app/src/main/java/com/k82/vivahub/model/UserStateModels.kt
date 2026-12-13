package com.k82.vivahub.model

data class QuestionUserState(
    val itemId: String,
    val subject: Subject,
    val mastered: Boolean = false,
    val bookmarked: Boolean = false,
    val note: String = "",
    val srsReps: Int = 0,
    val srsIntervalDays: Double = 0.0,
    val srsEase: Double = 2.5,
    val srsDueMs: Long = 0L,
    val srsLapses: Int = 0
)

enum class HighlightColor(val id: String, val label: String) {
    YELLOW("yellow", "Yellow"),
    GREEN("green", "Green"),
    PINK("pink", "Pink"),
    BLUE("blue", "Blue");

    companion object {
        fun fromId(id: String?): HighlightColor = entries.firstOrNull { it.id == id } ?: YELLOW
    }
}

data class HighlightSpan(
    val id: String,
    val itemId: String,
    val subject: Subject,
    val scope: String,
    val start: Int,
    val end: Int,
    val color: HighlightColor,
    val snippet: String
)

enum class AppThemeMode(val label: String) {
    SYSTEM("Follow System"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED Black");

    companion object {
        fun fromName(name: String?): AppThemeMode = entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

enum class ColorPaletteMode(val label: String) {
    MATERIAL_YOU("Material You (System)"),
    SUBJECT_ADAPTIVE("Subject Adaptive"),
    OCEAN("Ocean Cyan"),
    ORCHID("Orchid"),
    EMERALD("Emerald"),
    AMBER("Amber"),
    CRIMSON("Crimson");

    companion object {
        fun fromName(name: String?): ColorPaletteMode =
            entries.firstOrNull { it.name == name } ?: MATERIAL_YOU
    }
}

enum class ReadingFont(val label: String) {
    SANS("Sans Serif"),
    SERIF("Serif");

    companion object {
        fun fromName(name: String?): ReadingFont = entries.firstOrNull { it.name == name } ?: SANS
    }
}

enum class CardDensity(val label: String) {
    COMFORTABLE("Comfortable"),
    COMPACT("Compact");

    companion object {
        fun fromName(name: String?): CardDensity = entries.firstOrNull { it.name == name } ?: COMFORTABLE
    }
}

data class UiSettings(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val paletteMode: ColorPaletteMode = ColorPaletteMode.MATERIAL_YOU,
    val answerFontSizeSp: Float = 15f,
    val readingFont: ReadingFont = ReadingFont.SANS,
    val cardDensity: CardDensity = CardDensity.COMFORTABLE,
    val inlineExpandInBank: Boolean = false
)

data class StudyStateSnapshot(
    val statesById: Map<String, QuestionUserState> = emptyMap(),
    val highlightsById: Map<String, List<HighlightSpan>> = emptyMap(),
    val todayReviews: Int = 0
) {
    fun stateFor(id: String): QuestionUserState? = statesById[id]
    fun isMastered(id: String): Boolean = statesById[id]?.mastered == true
    fun isBookmarked(id: String): Boolean = statesById[id]?.bookmarked == true
    fun noteFor(id: String): String = statesById[id]?.note ?: ""
    fun highlightsFor(id: String): List<HighlightSpan> = highlightsById[id].orEmpty()

    fun hasDigestData(id: String): Boolean {
        val st = statesById[id]
        val hasNote = st != null && st.note.isNotBlank()
        val hasBm = st?.bookmarked == true
        val hasHl = highlightsById[id]?.isNotEmpty() == true
        return hasNote || hasBm || hasHl
    }
}
