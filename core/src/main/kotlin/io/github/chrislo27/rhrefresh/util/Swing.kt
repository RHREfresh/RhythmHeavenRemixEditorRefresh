package io.github.chrislo27.rhrefresh.util

import kotlin.math.roundToInt

/**
 * @param ratio 50..99
 * @param division 1.0 = 8th
 */
data class Swing(val ratio: Int, val division: Float) {

    companion object {
        const val ABS_MIN_SWING: Int = 1
        const val MIN_SWING: Int = 50
        const val MAX_SWING: Int = 75

        const val EIGHTH_DIVISION = 1.0f
        const val SIXTEENTH_DIVISION = 0.5f
        const val EIGHTH_SYMBOL = "8th ♪"
        const val SIXTEENTH_SYMBOL = "16th ♬"

        val STRAIGHT: Swing = Swing(50, EIGHTH_DIVISION)            // 50
        val LIGHT_SWING: Swing = Swing(51, EIGHTH_DIVISION)         // 51+
        val TRIPLET_SWING: Swing = Swing(67, EIGHTH_DIVISION)       // 67 - Triplet Swing
        val HARD_SWING: Swing = Swing(68, EIGHTH_DIVISION)          // 68+
        val DOTTED_HARD_SWING: Swing = Swing(75, EIGHTH_DIVISION)   // 75 - Dotted Hard Swing

        val SWING_NAMES: Map<Swing, String> =   mapOf(STRAIGHT to "Straight", LIGHT_SWING to "Soft Swing", TRIPLET_SWING to "Triplet Swing", HARD_SWING to "Hard Swing", DOTTED_HARD_SWING to "Dotted Hard Swing")
        val SWING_LIST: List<Swing> =           mapOf(STRAIGHT to "Straight", TRIPLET_SWING to "Triplet Swing").keys.toList()

        fun getSwingNameFromRatio(ratio: Int): String {
            return SWING_NAMES.entries.lastOrNull { entry -> entry.key.ratio <= ratio }?.let { entry ->
                if (entry.key == STRAIGHT && ratio != entry.key.ratio) {
                    SWING_NAMES[LIGHT_SWING]
                } else entry.value
            } ?: "Inverted Swing"
        }

        fun getNoteSymbolFromNoteType(noteType: Int): String {
            return when (noteType) {
                8 -> EIGHTH_SYMBOL
                16 -> SIXTEENTH_SYMBOL
                else -> "${noteType}th"
            }
        }
    }

    fun getSwingName(): String = getSwingNameFromRatio(ratio)

    fun getNoteSymbol(): String = getNoteSymbolFromNoteType((8f / division).roundToInt())

}
