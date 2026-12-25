package com.aayanrehman.realphotostudio.ui

import com.aayanrehman.realphotostudio.director.ShotSpec
import com.aayanrehman.realphotostudio.director.Subject

/** The shape of the photo. [ratio] is width divided by height, for a phone that stands up. */
enum class PhotoShape(val title: String, val ratio: Float) {
    USUAL("4:3", 3f / 4f),
    TALL("9:16", 9f / 16f),
    SQUARE("1:1", 1f),
    ;

    fun next(): PhotoShape = entries[(ordinal + 1) % entries.size]
}

/** One person from head to feet fills a tall photo. More people, or a face, need the usual width. */
fun shapeFor(shot: ShotSpec): PhotoShape = if (shot.fullBody && shot.subject == Subject.PERSON) PhotoShape.TALL else PhotoShape.USUAL
