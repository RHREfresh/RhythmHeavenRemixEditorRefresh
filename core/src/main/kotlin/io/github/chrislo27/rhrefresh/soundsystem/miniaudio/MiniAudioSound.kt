package io.github.chrislo27.rhrefresh.soundsystem.miniaudio

import games.rednblack.miniaudio.MASound
import games.rednblack.miniaudio.loader.MASoundLoaderParameters
import io.github.chrislo27.rhrefresh.soundsystem.FFmpeg
import io.github.chrislo27.rhrefresh.soundsystem.LoopParams
import io.github.chrislo27.rhrefresh.soundsystem.miniaudio.MiniAudioSoundSystem.miniAudio
import net.beadsproject.beads.ugens.SamplePlayer
import net.beadsproject.beads.ugens.Static

class MiniAudioSound(val audio: MASound) {

    val duration: Float = audio.length

    fun play(loop: Boolean, pitch: Float, rate: Float, volume: Float, position: Float){
        playWithLoop(pitch, rate, volume, position, if (loop) LoopParams.LOOP_FORWARDS_ENTIRE else LoopParams.NO_LOOP_FORWARDS)
    }

    fun playWithLoop(pitch: Float, rate: Float, volume: Float, position: Float, loopParams: LoopParams) {

//        val dur = duration
//        val clampedPosition = (position.coerceIn(-dur, dur))
//        player.player.position = (if (clampedPosition < 0) (dur + clampedPosition) else clampedPosition) * 1000
//        if (loopParams.startPoint > 0) {
//            player.player.setLoopStart(Static(player.player.context, loopParams.startPoint.toFloat() * 1000))
//        }
//        if (loopParams.endPoint > 0) {
//            player.player.setLoopEnd(Static(player.player.context, loopParams.endPoint.toFloat() * 1000))
//        }
        audio.seekTo(position)
        if(loopParams.loopType != SamplePlayer.LoopType.NO_LOOP_FORWARDS){
            if(loopParams.endPoint != -1L){
                audio.setLoopInPCMFrames(loopParams.startPoint, loopParams.endPoint)
            }
            audio.isLooping = true
        }
        audio.setPitch(pitch)
        audio.volume = volume
        audio.seekTo(position)

        audio.play()
    }

    fun play(){
        audio.play()
    }

    fun setPitch(pitch: Float) {
        audio.setPitch(pitch)
    }

    fun setRate(rate: Float) {
    }

    fun setVolume(vol: Float) {
        audio.volume = vol
    }

    fun pause() {
        audio.pause()
    }

    fun stop() {
        audio.stop()
    }

    fun dispose(){
        audio.dispose()
    }
}