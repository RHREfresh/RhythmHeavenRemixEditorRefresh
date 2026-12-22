package io.github.chrislo27.rhrefresh.soundsystem.miniaudio

import com.badlogic.gdx.files.FileHandle
import com.badlogic.gdx.math.MathUtils
import games.rednblack.miniaudio.MADeviceInfo
import games.rednblack.miniaudio.MASound
import games.rednblack.miniaudio.MAVisualizerListener
import games.rednblack.miniaudio.MiniAudio
import games.rednblack.miniaudio.gdxaudio.GdxMiniAudio
import games.rednblack.miniaudio.mix.MAVisualizerNode
import io.github.chrislo27.rhrefresh.soundsystem.FFmpeg
import kotlin.math.exp


object MiniAudioSoundSystem{

    val miniAudio: MiniAudio = MiniAudio()

    val availableDevices: Array<MADeviceInfo?> = miniAudio.availableDevices.filter { device -> !device.isCapture }.toTypedArray()
    val defaultDevice = miniAudio.availableDevices.filter { device -> !device.isCapture && device.isDefault }[0]

    val samplerate: Int
        get(){
            return miniAudio.sampleRate
        }
    var volume: Float = 1f
        set(newVolume){
            val correctedVolume = (exp(6.908*newVolume)/1000).toFloat()
            miniAudio.setMasterVolume(correctedVolume)
            field = correctedVolume
        }

    val visualizerNode = MAVisualizerNode(miniAudio)
    var currentSamples: FloatArray? = null

    var currentDevice: MADeviceInfo = defaultDevice

    val addressList: MutableList<Long> = mutableListOf()

    init{
        visualizerNode.listener = MAVisualizerListener { pcmData, totalSamples, channels -> currentSamples = pcmData }
        miniAudio.attachToEngineOutput(visualizerNode, 0)
    }

    private fun frameToMs(frame: Int, samplerate: Int, channelCount: Int): Float{
        return (frame/channelCount).div(samplerate.toFloat())
    }

    fun changeDevice(device: MADeviceInfo){
        currentDevice = device
        miniAudio.changeDevice(device, null)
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
        visualizerNode.attachToThisNode(music.audio,0)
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

    fun pauseAll(){
        for(address in addressList){
            miniAudio.pauseSound(address)
        }
    }

    fun newSound(handle: FileHandle): MASound {
        val newSound = miniAudio.createSound(handle.file().absolutePath)
        visualizerNode.attachToThisNode(newSound,0)
        addressList.add(newSound.address)
        return newSound
    }

    fun duplicateAudio(maSound: MASound): MiniAudioSound {
        val newSound = MiniAudioSound(miniAudio.cloneSound(maSound))
        visualizerNode.attachToThisNode(newSound.audio,0)
        addressList.add(newSound.audio.address)
        return newSound
    }

    // This is stupid oh my GOD
    fun playInternalSound(handle: FileHandle){
        val gdxMiniAudio = GdxMiniAudio(miniAudio)
        val sound = gdxMiniAudio.newSound(handle)
        sound.play()
    }

    fun dispose(){
        miniAudio.dispose()
    }
}