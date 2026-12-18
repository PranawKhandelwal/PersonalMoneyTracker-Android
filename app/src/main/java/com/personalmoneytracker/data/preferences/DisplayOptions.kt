package com.personalmoneytracker.data.preferences

data class DisplayOptions(
    val accent: String = "0F5C46",
    val font: Int = 100,
    val density: Int = 100,
    val reduceMotion: Boolean = false,
    val date: Int = 0,
    val grouping: Int = 0,
    val decimals: Boolean = false,
    val haptics: Boolean = true
) {
    fun encode() = listOf(accent, font, density, reduceMotion, date, grouping, decimals, haptics).joinToString("|")

    companion object {
        fun decode(raw: String?): DisplayOptions {
            if (raw == null) return DisplayOptions()
            val fields = raw.split('|')
            require(fields.size == 8 && fields[0].matches(Regex("[0-9A-Fa-f]{6}")))
            return DisplayOptions(fields[0], fields[1].toInt().also { require(it in 85..130) },
                fields[2].toInt().also { require(it in 90..110) }, fields[3].toBooleanStrict(),
                fields[4].toInt().also { require(it in 0..3) }, fields[5].toInt().also { require(it in 0..2) },
                fields[6].toBooleanStrict(), fields[7].toBooleanStrict())
        }
    }
}
