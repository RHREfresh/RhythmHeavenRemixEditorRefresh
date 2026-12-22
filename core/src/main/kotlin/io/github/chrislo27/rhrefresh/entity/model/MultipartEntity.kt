package io.github.chrislo27.rhrefresh.entity.model

import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.math.Rectangle
import io.github.chrislo27.rhrefresh.RHREfreshApplication
import io.github.chrislo27.rhrefresh.editor.Editor
import io.github.chrislo27.rhrefresh.editor.Tool
import io.github.chrislo27.rhrefresh.entity.Entity
import io.github.chrislo27.rhrefresh.undoredo.ReversibleAction
import io.github.chrislo27.rhrefresh.sfxdb.datamodel.ContainerModel
import io.github.chrislo27.rhrefresh.sfxdb.datamodel.Datamodel
import io.github.chrislo27.rhrefresh.sfxdb.datamodel.impl.CuePointer
import io.github.chrislo27.rhrefresh.track.PlaybackCompletion
import io.github.chrislo27.rhrefresh.track.Remix
import io.github.chrislo27.toolboks.util.gdxutils.drawRect
import io.github.chrislo27.toolboks.util.gdxutils.fillRect
import io.github.chrislo27.toolboks.util.gdxutils.intersects
import kotlin.math.max
import kotlin.math.min


abstract class MultipartEntity<out M>(remix: Remix, datamodel: M)
    : ModelEntity<M>(remix, datamodel), IRepitchable, ISoundDependent, IVolumetric
        where M : Datamodel, M : ContainerModel {

    override var semitone: Int = 0
        set(value) {
            val change = value - field
            field = value

            if (RHREfreshApplication.instance.settings.advIgnorePitchRestrictions) {
                for(cue in internal){
                    if(cue is IRepitchable && !cue.ignorePitching){
                        cue.semitone += change
                    }
                }
//                internal.filterIsInstance<IRepitchable>()
//                        .forEach { it.semitone += change }
            } else {
                internal.filterIsInstance<IRepitchable>()
                        .filter(IRepitchable::canBeRepitched)
                        .forEach { it.semitone += change }
            }
        }
    override val canBeRepitched: Boolean by IRepitchable.anyInModel(datamodel)

    override var playbackCompletion: PlaybackCompletion = super.playbackCompletion
        set(value) {
            field = value
            when (field) {
                PlaybackCompletion.FINISHED -> {
                    internal.forEach { it.playbackCompletion = PlaybackCompletion.FINISHED }
                }
                PlaybackCompletion.WAITING -> {
                    internal.forEach { it.playbackCompletion = PlaybackCompletion.WAITING }
                }
                else -> {
                }
            }
        }
    protected val internal: MutableList<Entity> = mutableListOf()
    open val shouldRenderInternal: Boolean = true
    protected var internalWidth: Float = computeInternalWidth()

    override var volumePercent: Int = IVolumetric.DEFAULT_VOLUME
        set(value) {
            field = value.coerceIn(volumeRange)
            updateInternalVolumes()
        }
    override var volumeCoefficient: Float = 1f
        set(value) {
            field = value
            updateInternalVolumes()
        }
    override val isMuted: Boolean
        get() = IVolumetric.isRemixMutedExternally(remix)
    override val isVolumetric: Boolean
        get() {
            return internal.any { it is IVolumetric && it.isVolumetric }
        }

    init {
        this.bounds.height = (1f +
                (datamodel.cues.maxByOrNull(CuePointer::track)?.track ?: error("No cues in datamodel")))
                .coerceAtLeast(1f)
    }

    private fun updateInternalVolumes() {
        internal.filterIsInstance<IVolumetric>()
                .forEach {
                    if (it.isVolumetric && it !== this) { // Reference equality check ensures no accidental recursion
                        it.volumeCoefficient = (volumePercent / 100f) * volumeCoefficient
                    }
                }
    }

    open fun getInternalEntities(): List<Entity> {
        return internal
    }

    protected fun computeInternalWidth(): Float {
        return internal.maxByOrNull { it.bounds.x + it.bounds.width }?.run {
            this.bounds.x + this.bounds.width - this@MultipartEntity.bounds.x
        } ?: bounds.width
    }

    override fun inRenderRange(start: Float, end: Float): Boolean {
        return bounds.x + lerpDifference.x + internalWidth >= start && bounds.x + lerpDifference.x <= end
    }

    override fun getLowerUpdateableBound(): Float {
        return min(bounds.x, internal.minByOrNull { it.getLowerUpdateableBound() }?.getLowerUpdateableBound() ?: bounds.x)
    }

    override fun getUpperUpdateableBound(): Float {
        return max(bounds.x + internalWidth, internal.maxByOrNull { it.getUpperUpdateableBound() }?.getUpperUpdateableBound() ?: (bounds.x + internalWidth))
    }

    protected open fun translateInternal(oldBounds: Rectangle, changeWidths: Boolean = false,
                                         scaleBeats: Boolean = false) {
        internal.forEach {
            it.updateBounds {
                if (!scaleBeats) {
                    it.bounds.x = (it.bounds.x - oldBounds.x) + bounds.x
                } else {
                    it.bounds.x = ((it.bounds.x - oldBounds.x) / oldBounds.width) * bounds.width + bounds.x
                }
                it.bounds.y = (it.bounds.y - oldBounds.y) + bounds.y

                if (changeWidths) {
                    it.bounds.width = (it.bounds.width / oldBounds.width) * bounds.width
                }
            }
        }
    }

    fun createSplittingAction(editor: Editor): ReversibleAction<Remix> {
        return object : ReversibleAction<Remix> {

            val original = this@MultipartEntity
            val internalCache = internal.toList()
            val wasSelected = original in editor.selection

            override fun redo(context: Remix) {
                context.removeEntity(original, false)
                context.addEntities(internalCache, false)

                if (wasSelected) {
                    editor.selection = editor.selection.filterNot { it == original }
                    //editor.selection += internalCache
                }

                internalCache.forEach {
                    it.updateInterpolation(true)
                }
            }

            override fun undo(context: Remix) {
                context.removeEntities(internalCache, false)
                context.addEntity(original)
                if (wasSelected) {
                    //editor.selection = editor.selection.filterNot { it in internalCache }
                    editor.selection += original

                }
                original.updateInterpolation(true)
            }

        }
    }

    fun canSplitWithoutColliding(): Boolean {
        return  internal.all { it.inTrackBounds() } &&  // All internal entities should be in track bounds
                remix.entities.filter {                 // All external entities should not collide
                    it !== this && it !in internal }.none { target ->
                    internal.any { it.bounds.intersects(target.bounds) }
                }
    }

    override fun renderBeforeText(editor: Editor, batch: SpriteBatch) {
        super.renderBeforeText(editor, batch)
        if (shouldRenderInternal) {
            val batchColor = batch.color.cpy() // copy so it wont recursively change

            internal.forEach {
                if (
                    !it.hideWhenInternal ||
                    editor.currentTool == Tool.MULTIPART_SPLIT
                    )
                {
                    batch.setColor(batchColor.r, batchColor.g, batchColor.b, batchColor.a * 0.15f)
                    batch.fillRect(
                        it.bounds.x + lerpDifference.x,
                        it.bounds.y + lerpDifference.y,
                        it.bounds.width,
                        it.bounds.height
                    )
                    batch.setColor(batchColor.r, batchColor.g, batchColor.b, batchColor.a * 0.6f)
                    batch.drawRect(
                        it.bounds.x + lerpDifference.x,
                        it.bounds.y + lerpDifference.y,
                        it.bounds.width,
                        it.bounds.height,
                        editor.toScaleX(BORDER),
                        editor.toScaleY(BORDER)
                    )
                }
            }
        }
    }

    abstract fun updateInternalCache(oldBounds: Rectangle)

    override fun onBoundsChange(old: Rectangle) {
        super.onBoundsChange(old)
        updateInternalCache(old)
        internalWidth = computeInternalWidth()
    }

    override fun isFinished(): Boolean {
        if (internal.isEmpty()) {
            return super.isFinished()
        }
        return internal.all(Entity::isFinished)
    }

    override fun onStart() {
        internal.filter {
            it.bounds.x + it.bounds.width < remix.beat
        }.forEach {
            it.playbackCompletion = PlaybackCompletion.FINISHED
        }
    }

    override fun whilePlaying() {
        internal.forEach { remix.entityUpdate(it) }
    }

    override fun onEnd() {
    }

    final override fun preloadSounds() {
        internal.filterIsInstance<ISoundDependent>().forEach { it.preloadSounds() }
        onPreloadSounds()
    }

    protected open fun onPreloadSounds() {
    }

    final override fun unloadSounds() {
        internal.filterIsInstance<ISoundDependent>().forEach { it.unloadSounds() }
        onUnloadSounds()
    }

    protected open fun onUnloadSounds() {

    }
}