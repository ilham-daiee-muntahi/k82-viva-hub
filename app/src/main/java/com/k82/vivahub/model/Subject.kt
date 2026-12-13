package com.k82.vivahub.model

enum class Subject(
    val id: String,
    val title: String,
    val shortTitle: String,
    val supportsBoards: Boolean,
    val supportsPapers: Boolean,
    val supportsCardFinder: Boolean,
    val supportsSoeSets: Boolean
) {
    ANATOMY(
        id = "anatomy",
        title = "Anatomy",
        shortTitle = "Anatomy",
        supportsBoards = true,
        supportsPapers = false,
        supportsCardFinder = true,
        supportsSoeSets = false
    ),
    BIOCHEMISTRY(
        id = "biochemistry",
        title = "Biochemistry",
        shortTitle = "Biochem",
        supportsBoards = false,
        supportsPapers = true,
        supportsCardFinder = false,
        supportsSoeSets = true
    ),
    PHYSIOLOGY(
        id = "physiology",
        title = "Physiology",
        shortTitle = "Physio",
        supportsBoards = false,
        supportsPapers = true,
        supportsCardFinder = false,
        supportsSoeSets = true
    );

    companion object {
        fun fromId(id: String?): Subject = entries.firstOrNull { it.id == id } ?: ANATOMY

        fun inferFromItemId(itemId: String): Subject = when {
            itemId.startsWith("BC-", ignoreCase = true) -> BIOCHEMISTRY
            itemId.startsWith("PH-", ignoreCase = true) -> PHYSIOLOGY
            else -> ANATOMY
        }
    }
}
