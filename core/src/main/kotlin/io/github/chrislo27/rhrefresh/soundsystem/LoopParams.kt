package io.github.chrislo27.rhrefresh.soundsystem

data class LoopParams(val loopType: LoopType, val startPoint: Long, val endPoint: Long) {

    enum class LoopType {
        NO_LOOP_FORWARDS,
        LOOP_FORWARDS
    }

    companion object {
        val NO_LOOP_FORWARDS = LoopParams(LoopType.NO_LOOP_FORWARDS, 0, 0)
        val LOOP_FORWARDS_ENTIRE = LoopParams(LoopType.LOOP_FORWARDS, 0, -1)
    }
}

