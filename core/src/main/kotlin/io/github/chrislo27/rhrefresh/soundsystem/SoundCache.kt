package io.github.chrislo27.rhrefresh.soundsystem

import com.badlogic.gdx.files.FileHandle
import games.rednblack.miniaudio.MASound
import io.github.chrislo27.rhrefresh.soundsystem.beads.BeadsAudio
import io.github.chrislo27.rhrefresh.soundsystem.beads.BeadsSoundSystem
import io.github.chrislo27.rhrefresh.soundsystem.miniaudio.MiniAudioSound
import io.github.chrislo27.rhrefresh.soundsystem.miniaudio.MiniAudioSoundSystem
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentMap


/**
 * Singleton handler for sound data and reference counting.
 */
object SoundCache {

    private data class AudioPtrData(val pointer: AudioPointer, var numReferences: Int)

    private val cache: ConcurrentMap<SampleID, AudioPtrData> = ConcurrentHashMap()

    fun getNumLoaded(): Int = cache.size
    fun getTotalReferences(): Int = cache.values.sumOf { it.numReferences }
    
    /**
     * Loads the audio file and increments the internal reference counter.
     */
    fun load(id: SampleID): AudioPointer {
        val ptrData = cache[id]
        if (ptrData == null) {
            // Create and load the audio pointer
            if (id.derivative.isUnmodified()) {
                val newData = AudioPtrData(AudioPointer(id,
                        MiniAudioSoundSystem.newSound(FileHandle(id.file))), 1)
                cache[id] = newData
                return newData.pointer
            } else {
                // Depends on parent unmodified derivative version of sample
                // This derivative is a dependency on the parent (counts towards # of references)
                // Create the derivative
                val derivative = id.derivative
                val tmpFile: File = File.createTempFile("rhre-lampshade-derivative-gen-", ".wav").apply {
                    deleteOnExit()
                }
                FFmpeg.processStreams(id.file, tmpFile,
                                            derivative.tempoPercent, derivative.pitchSemitones)
                val moddedMASound: MASound = MiniAudioSoundSystem.newSound(FileHandle(tmpFile))
                tmpFile.delete()
                
                val newData = AudioPtrData(AudioPointer(id, moddedMASound), 1)
                cache[id] = newData
                return newData.pointer
            }
        } else {
            ptrData.numReferences++
            return ptrData.pointer
        }
    }

    /**
     * Decrements the internal reference counter for this sample ID.
     * If the ref. counter is <= zero then the entire sample is unloaded.
     */
    fun unload(id: SampleID) {
        val ptrData = cache[id]
        if (ptrData != null) {
            ptrData.numReferences--
            // Unload if no more references are held
            if (ptrData.numReferences <= 0) {
                cache.remove(id, ptrData)
                // If this is a derivative, we have to also handle dereferencing the parent
                if (!id.derivative.isUnmodified()) {
                    unload(id.copy(derivative = Derivative.NO_CHANGES))
                }
            }
        }
    }

    /**
     * Unloads all samples.
     */
    fun unloadAll() {
        cache.clear()
    }
    
    /**
     * Unloads all derivative samples.
     */
    fun unloadAllDerivatives() {
        cache.keys.filter { !it.derivative.isUnmodified() }.forEach {
            cache.remove(it)
            unload(it.copy(derivative = Derivative.NO_CHANGES))
        }
    }

}

/**
 * A simple parameter class for SoundStretch.
 */
data class Derivative(val tempoPercent: Float, val pitchSemitones: Float, val ratePercent: Float = 0f) {

    companion object {
        val NO_CHANGES: Derivative = Derivative(1f, 0f, 0f).apply {
            require(this.isUnmodified())
        }
    }

    fun isUnmodified(): Boolean = tempoPercent == 1f && pitchSemitones == 0f && ratePercent == 0f
}


/**
 * Data class pointing to the sound file and what derivative params it has.
 */
data class SampleID(val file: File, val derivative: Derivative)

/**
 * Contains sample data for a given audio file.
 */
class AudioPointer(val sampleID: SampleID, val maSound: MASound) {

    val derivative: Derivative
        get() = sampleID.derivative
    
}
