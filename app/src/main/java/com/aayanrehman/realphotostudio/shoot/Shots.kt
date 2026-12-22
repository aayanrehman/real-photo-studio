package com.aayanrehman.realphotostudio.shoot

import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.director.ShotSpec

/** One photo in the set, with its text and its camera target. */
data class Shot(
    val spec: ShotSpec,
    private val englishTitle: String,
    private val hindiTitle: String,
    private val englishTip: String,
    private val hindiTip: String,
) {
    val id: String get() = spec.id
    fun title(language: Language) = if (language == Language.HINDI) hindiTitle else englishTitle
    fun tip(language: Language) = if (language == Language.HINDI) hindiTip else englishTip
}

val SHOTS = listOf(
    Shot(
        ShotSpec("portrait", 0.28f..0.48f, 0.28f..0.52f, 0f..12f, wantsSmile = true),
        "Portrait", "पोर्ट्रेट",
        "Plain top. Face a window.", "सादे कपड़े। खिड़की की तरफ़ मुँह।",
    ),
    Shot(
        ShotSpec("formal", 0.20f..0.34f, 0.22f..0.45f, 0f..12f, wantsSmile = false),
        "Formal", "फ़ॉर्मल",
        "Shirt or blazer. Plain wall.", "शर्ट या ब्लेज़र। सादी दीवार।",
    ),
    Shot(
        ShotSpec("candid", 0.18f..0.34f, 0.22f..0.48f, 10f..35f, wantsSmile = true),
        "Candid", "कैंडिड",
        "Look a little to one side.", "थोड़ा एक तरफ़ देखिए।",
    ),
    Shot(
        ShotSpec("full", 0.08f..0.15f, 0.10f..0.35f, 0f..20f, wantsSmile = false),
        "Full length", "फ़ुल लेंथ",
        "Prop up the phone. Step back.", "फ़ोन टिकाइए। पीछे जाइए।",
    ),
)
