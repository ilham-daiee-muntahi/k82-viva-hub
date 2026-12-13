package com.k82.vivahub

enum class Subject(
    val id: String,
    val title: String,
    val subtitle: String,
    val assetUrl: String,
    val supportsFinder: Boolean
) {
    ANATOMY(
        id = "anatomy",
        title = "Anatomy",
        subtitle = "4,431 Qs · Board I & II + 170 K-80 Cards",
        assetUrl = "https://appassets.androidplatform.net/web/anatomy/index.html",
        supportsFinder = true
    ),
    BIOCHEMISTRY(
        id = "biochemistry",
        title = "Biochemistry",
        subtitle = "3,451 Qs · Paper I & II + SOE Sets",
        assetUrl = "https://appassets.androidplatform.net/web/biochemistry/index.html",
        supportsFinder = false
    ),
    PHYSIOLOGY(
        id = "physiology",
        title = "Physiology",
        subtitle = "1,507 Qs · Paper I & II + SOE Sets",
        assetUrl = "https://appassets.androidplatform.net/web/physiology/index.html",
        supportsFinder = false
    );

    companion object {
        fun fromId(id: String?): Subject = entries.firstOrNull { it.id == id } ?: ANATOMY
    }
}
