package io.github.chrislo27.rhrefresh.editor.stage

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.utils.Align
import io.github.chrislo27.rhrefresh.PreferenceKeys
import io.github.chrislo27.rhrefresh.RHREfreshApplication
import io.github.chrislo27.rhrefresh.editor.ClickOccupation
import io.github.chrislo27.rhrefresh.editor.Editor
import io.github.chrislo27.rhrefresh.screen.EditorScreen
import io.github.chrislo27.rhrefresh.soundsystem.BeadsSoundSystem
import io.github.chrislo27.toolboks.registry.AssetRegistry
import io.github.chrislo27.toolboks.ui.Button
import io.github.chrislo27.toolboks.ui.ImageLabel
import io.github.chrislo27.toolboks.ui.MovingArrow
import io.github.chrislo27.toolboks.ui.Stage
import io.github.chrislo27.toolboks.ui.UIElement
import io.github.chrislo27.toolboks.ui.UIPalette
import io.github.chrislo27.toolboks.ui.TextLabel
import kotlin.math.ceil
import kotlin.math.exp

class VolumeButton(val editor: Editor, palette: UIPalette, parent: UIElement<EditorScreen>, stage: Stage<EditorScreen>, private val buttonSize: Float, private val padding: Float
) : Button<EditorScreen>(palette, parent, stage) {

    private val preferences = Gdx.app.getPreferences("RHREFRESH")
    var currentVolume = preferences.getFloat(PreferenceKeys.SETTINGS_AUDIO_VOLUME)
    private val volumeInPercentage: String
        get() = "%.0f".format(currentVolume * 100)

    companion object {
        private val texRegions: List<TextureRegion> by lazy {
            listOf(
                "ui_icon_volume_0",
                "ui_icon_volume_1",
                "ui_icon_volume_2",
                "ui_icon_volume"
            ).map {
                TextureRegion(AssetRegistry.get<Texture>(it))
            }
        }
    }

    private val volumeImage = ImageLabel(palette, parent, stage).apply {
        renderType = ImageLabel.ImageRendering.RENDER_FULL
        background = true
        visible = false
        image = TextureRegion(RHREfreshApplication.instance.volumeBar)
    }

    private val volumeArrow = MovingArrow(palette, parent, stage).apply {
        visible = false
    }

    private val volumeLabel = TextLabel(palette.copy(ftfont = editor.main.defaultBorderedFontFTF), parent, stage).apply {
        isLocalizationKey = false
        text = "$volumeInPercentage%"
        textAlign = Align.left
        textWrapping = false
        fontScaleMultiplier = 0.75f
        location.set(volumeImage.location)
        visible = false
    }

    private fun initializeSlider() {
        stage.elements += volumeImage
        stage.elements += volumeArrow
        stage.elements += volumeLabel

        val endX = buttonSize * 3 + padding * 3

        volumeImage.location.set(
            screenX = 1f - (buttonSize * 6 + endX),
            screenY = -1.125f,
            screenWidth = buttonSize * 6
        )

        volumeArrow.percentage = currentVolume
        volumeArrow.location.set(volumeImage.location)
        volumeLabel.location.set(volumeImage.location)

        volumeArrow.onPercentageChange = { volume -> updateVolume(volume) }
    }

    private fun updateVolume(volume: Float) {
        currentVolume = volume
        BeadsSoundSystem.audioContext.out.gain =
            if (volume <= 0f) {
                0f
            } else {
                (exp(6.908 * volume) / 1000).toFloat()
            }

        preferences.putFloat(PreferenceKeys.SETTINGS_AUDIO_VOLUME, volume)
        volumeArrow.percentage = currentVolume
        volumeLabel.text = "$volumeInPercentage%"
    }

    init {
        addLabel(ImageLabel(palette, this, this.stage).apply {
            this.renderType = ImageLabel.ImageRendering.ASPECT_RATIO
            this.image = null
        })
        initializeSlider()
    }

    private val label: ImageLabel<EditorScreen>
        get() = labels.first() as ImageLabel
    private var lastIconIndex = -1

    private fun getVolumeIconIndex(volume: Float): Int {
        return when {
            volume <= 0.0f      -> 0
            volume <= 0.50f     -> 1
            volume <= 0.75f     -> 2
            else                -> 3
        }
    }

    override fun render(screen: EditorScreen, batch: SpriteBatch, shapeRenderer: ShapeRenderer) {
        val iconIndex = getVolumeIconIndex(currentVolume)

        if (lastIconIndex != iconIndex) {
            lastIconIndex = iconIndex
            label.image = texRegions[iconIndex]
        }

        super.render(screen, batch, shapeRenderer)
    }


    private val setVolumes: List<Float> = listOf(
        0.0f,
        0.05f,
        0.1f,
        0.15f,
        0.2f,
        0.25f,
        0.3f,
        0.35f,
        0.4f,
        0.45f,
        0.5f,
        0.55f,
        0.6f,
        0.65f,
        0.7f,
        0.75f,
        0.8f,
        0.85f,
        0.9f,
        0.95f,
        1.0f
    ).sorted()
    override fun scrolled(amountX: Float, amountY: Float): Boolean {
        if (isMouseOver() || volumeImage.isMouseOver() &&
            editor.clickOccupation == ClickOccupation.None) {
            var index: Int = 0
            for (i in 1 until setVolumes.size) {
                if (setVolumes[i] <= currentVolume) {
                    index = i
                } else break
            }
            index += -ceil(amountY).toInt()
            index = index.coerceIn(0, setVolumes.size - 1)
            updateVolume(setVolumes[index])

            return true
        }
        return false
    }

    override fun onLeftClick(xPercent: Float, yPercent: Float) {
        super.onLeftClick(xPercent, yPercent)
        val show = !volumeImage.visible
        volumeImage.visible = show
        volumeArrow.visible = show
        volumeLabel.visible = show
    }

    override var tooltipText: String?
        set(_) {}
        get() {
            return "Volume ($volumeInPercentage%)"
        }
}