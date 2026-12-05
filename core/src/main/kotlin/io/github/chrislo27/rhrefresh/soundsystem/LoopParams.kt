package io.github.chrislo27.rhrefresh.soundsystem

import net.beadsproject.beads.ugens.SamplePlayer


data class LoopParams(val loopType: SamplePlayer.LoopType, val startPoint: Float, val endPoint: Float) {
    companion object {
        val NO_LOOP_FORWARDS = LoopParams(SamplePlayer.LoopType.NO_LOOP_FORWARDS, 0f, 0f)
        val LOOP_FORWARDS_ENTIRE = LoopParams(SamplePlayer.LoopType.LOOP_FORWARDS, 0f, -1f)
    }
}

