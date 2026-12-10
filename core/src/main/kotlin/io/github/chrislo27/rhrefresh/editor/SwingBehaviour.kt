package io.github.chrislo27.rhrefresh.editor


enum class SwingBehaviour(val localizationKey: String) {

    SWING_CAMERA("swingBehaviour.swingCamera"),
    LINEAR_CAMERA("swingBehaviour.linearCamera"),
    LINEAR_PLAYBACK("swingBehaviour.linearPlayback");

    companion object {
        val VALUES = SwingBehaviour.entries
        val MAP = VALUES.associateBy { it.name }
    }

}