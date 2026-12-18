package io.github.chrislo27.rhrefresh.soundsystem.miniaudio

import com.badlogic.gdx.files.FileHandle
import com.badlogic.gdx.math.MathUtils
import games.rednblack.miniaudio.MASound
import games.rednblack.miniaudio.MiniAudio
import games.rednblack.miniaudio.config.MAContextConfiguration
import games.rednblack.miniaudio.config.MAEngineConfiguration
import games.rednblack.miniaudio.config.MASoundConfiguration
import io.github.chrislo27.rhrefresh.soundsystem.FFmpeg

object MiniAudioSoundSystem{

    var miniAudio: MiniAudio
    init{
        val config = MAEngineConfiguration()
//        config.sampleRate = 32000
        miniAudio = MiniAudio(MAContextConfiguration(), config)
    }

    val samplerate: Int
        get(){
            return miniAudio.sampleRate
        }
    var volume: Float = 1f
        set(newVolume: Float){
            miniAudio.setMasterVolume(newVolume)
            field = newVolume
        }

    val addressList: MutableList<Long> = mutableListOf()

    private fun frameToMs(frame: Int, samplerate: Int, channelCount: Int): Float{
        return (frame/channelCount).div(samplerate.toFloat())
    }

    fun newMusic(handle: FileHandle): MiniAudioMusic {
        val musicStartFrames:Float = run{
            val musicDecoder = miniAudio.createDecoder(handle.file().absolutePath)
            val musicLength = musicDecoder.lengthInFrames.toInt()
            val musicInfo = FFmpeg.createMultimediaObject(handle.file()).info.audio
            val chunk = FloatArray(musicLength * musicInfo.channels)
            musicDecoder.readFrames(chunk)
            for((i,frame) in chunk.withIndex()){
                if(!MathUtils.isEqual(frame, 0f, 0.0005f)){
                    return@run frameToMs(i, musicInfo.samplingRate, musicInfo.channels)
                }
            }
            -1f
        }
        val music = MiniAudioMusic(miniAudio.createSound(handle.file().absolutePath), musicStartFrames)
        return music
    }

    fun stopAll(){
        //Do not actually
//        for(address in addressList){
//            miniAudio.stopSound(address, 1000)
//        }
        //Do actually
        for(address in addressList){
            miniAudio.stopSound(address)
        }
    }

    fun newSound(handle: FileHandle): MASound {
        val newSound = miniAudio.createSound(handle.file().absolutePath)
        addressList.add(newSound.address)
        return newSound
    }

    fun newSoundWithLooping(handle: FileHandle, loopStart: Float, loopEnd: Float): MASound {
        val soundConfig = MASoundConfiguration()
        val soundInfo = FFmpeg.createMultimediaObject(handle.file()).info.audio
        soundConfig.loopPointBegInPCMFrames = (soundInfo.samplingRate * loopStart).toLong()
        soundConfig.loopPointEndInPCMFrames = (soundInfo.samplingRate * loopEnd).toLong()
        val newSound = miniAudio.createSound(handle.file().absolutePath,soundConfig)
        addressList.add(newSound.address)
        return newSound
    }

    fun duplicateAudio(maSound: MASound): MiniAudioSound {
        val newSound = MiniAudioSound(miniAudio.cloneSound(maSound))
        addressList.add(newSound.audio.address)
        return newSound
    }

    fun dispose(){
        miniAudio.dispose()
    }
}