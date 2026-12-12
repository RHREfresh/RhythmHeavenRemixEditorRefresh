package io.github.chrislo27.rhrefresh.screen

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.Preferences
import com.badlogic.gdx.audio.Sound
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.utils.Align
import io.github.chrislo27.rhrefresh.PreferenceKeys
import io.github.chrislo27.rhrefresh.RHREfresh
import io.github.chrislo27.rhrefresh.RHREfreshApplication
import io.github.chrislo27.rhrefresh.RemixRecovery
import io.github.chrislo27.rhrefresh.analytics.AnalyticsHandler
import io.github.chrislo27.rhrefresh.git.GitHelper
import io.github.chrislo27.rhrefresh.modding.ModdingGame
import io.github.chrislo27.rhrefresh.modding.ModdingUtils
import io.github.chrislo27.rhrefresh.screen.info.InfoScreen
import io.github.chrislo27.rhrefresh.sfxdb.SFXDatabase
import io.github.chrislo27.rhrefresh.soundsystem.FFmpeg
import io.github.chrislo27.rhrefresh.soundsystem.SoundCache
import io.github.chrislo27.rhrefresh.stage.GenericStage
import io.github.chrislo27.rhrefresh.stage.TrueCheckbox
import io.github.chrislo27.rhrefresh.track.tracker.TrackerValueChange
import io.github.chrislo27.rhrefresh.track.tracker.tempo.TempoChange
import io.github.chrislo27.rhrefresh.util.FadeIn
import io.github.chrislo27.rhrefresh.util.FadeOut
import io.github.chrislo27.rhrefresh.util.TinyFDWrapper
import io.github.chrislo27.rhrefresh.util.attemptRememberDirectory
import io.github.chrislo27.rhrefresh.util.getDefaultDirectory
import io.github.chrislo27.toolboks.Toolboks
import io.github.chrislo27.toolboks.ToolboksScreen
import io.github.chrislo27.toolboks.i18n.Localization
import io.github.chrislo27.toolboks.registry.AssetRegistry
import io.github.chrislo27.toolboks.registry.ScreenRegistry
import io.github.chrislo27.toolboks.transition.TransitionScreen
import io.github.chrislo27.toolboks.ui.Button
import io.github.chrislo27.toolboks.ui.ImageLabel
import io.github.chrislo27.toolboks.ui.TextField
import io.github.chrislo27.toolboks.ui.TextLabel
import io.github.chrislo27.toolboks.ui.UIElement
import io.github.chrislo27.toolboks.util.gdxutils.fillRect
import io.github.chrislo27.toolboks.util.gdxutils.getInputX
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import org.eclipse.jgit.api.errors.RefNotFoundException
import java.awt.Desktop
import java.io.File
import kotlin.system.measureNanoTime


class AdvancedOptionsScreen(main: RHREfreshApplication) : ToolboksScreen<RHREfreshApplication, AdvancedOptionsScreen>(main) {

    override val stage: GenericStage<AdvancedOptionsScreen>
    private val preferences: Preferences
        get() = main.preferences
    private var didChangeSettings: Boolean = false
    private var didChangeSfxDbPreferences: Boolean = false

    private val moddingGameLabel: TextLabel<AdvancedOptionsScreen>
    private val moddingGameWarningLabel: TextLabel<AdvancedOptionsScreen>
    private val sfxDbWarningLabel: TextLabel<AdvancedOptionsScreen>
    private val sfxDbBranchLabel: TextLabel<AdvancedOptionsScreen>
    private var seconds = 0f

    private val reloadMetadataButton: Button<AdvancedOptionsScreen>
    private val ffmpegExecutableButton: Button<AdvancedOptionsScreen>

    private val switchSFXDBField: TextField<AdvancedOptionsScreen>

    private var isChooserOpen = false
        set(value) {
            field = value
            this.stage.backButton.enabled = !isChooserOpen
        }

    init {
        val palette = main.uiPalette
        stage = GenericStage(main.uiPalette, null, main.defaultCamera)

        stage.titleIcon.image = TextureRegion(AssetRegistry.get<Texture>("ui_icon_small_gear"))
        stage.titleLabel.isLocalizationKey = true
        stage.titleLabel.text = "screen.advOptions"
        stage.backButton.visible = true
        stage.onBackButtonClick = {
            if (didChangeSfxDbPreferences) {
                main.screen = ScreenRegistry.getNonNull("databaseUpdate")
            } else {
                main.screen = ScreenRegistry.getNonNull("info")
            }
        }

        val bottom = stage.bottomStage
        // Advanced Options setting
        bottom.elements += TrueCheckbox(palette, bottom, bottom).apply {
            this.checked = main.settings.advancedOptions

            this.textLabel.apply {
                this.isLocalizationKey = true
                this.textWrapping = false
                this.textAlign = Align.left
                this.text = "screen.advOptions.othersCheckbox"
            }
            this.leftClickAction = { _, _ ->
                main.settings.advancedOptions = checked
                didChangeSettings = true
                main.settings.persist()
            }
            this.location.set(screenX = 0.15f, screenWidth = 0.7f)
        }

        val centre = stage.centreStage
        val padding = 0.025f
        val buttonWidth = 0.4f
        val buttonHeight = 0.1f
        val fontScale = 0.75f

        moddingGameLabel = TextLabel(palette, centre, centre).apply {
            this.isLocalizationKey = false
            this.text = ""
            this.textWrapping = false
            this.fontScaleMultiplier = 0.85f
            this.textAlign = Align.top or Align.center
            this.location.set(screenX = padding,
                              screenY = padding,
                              screenWidth = buttonWidth,
                              screenHeight = buttonHeight * 3 + padding * 2)
        }
        centre.elements += moddingGameLabel
        moddingGameWarningLabel = TextLabel(palette, centre, centre).apply {
            this.isLocalizationKey = true
            this.text = ""
            this.textWrapping = false
            this.fontScaleMultiplier = 0.85f
            this.textAlign = Align.top or Align.center
            this.location.set(screenX = padding,
                              screenY = padding * 4 + buttonHeight * 3,
                              screenWidth = buttonWidth,
                              screenHeight = buttonHeight * 2 + padding)
        }
        centre.elements += moddingGameWarningLabel
        // Modding game reference
        centre.elements += object : Button<AdvancedOptionsScreen>(palette, centre, centre) {
            private fun updateText() {
                val game = ModdingUtils.currentGame
                val underdeveloped = game.underdeveloped
                textLabel.text = Localization["screen.advOptions.modding.gameSelected",if (underdeveloped) "[ORANGE]" else "",game.fullName]
                updateLabels()
            }

            private fun persist() {
                ModdingUtils.currentGame = ModdingGame.VALUES[index]
                preferences.putString(PreferenceKeys.ADVOPT_REF_RH_GAME, ModdingUtils.currentGame.id).flush()
                didChangeSettings = true
            }

            private var index: Int = run {
                val default = ModdingGame.DEFAULT_GAME
                val pref = preferences.getString(PreferenceKeys.ADVOPT_REF_RH_GAME, default.id)
                val values = ModdingGame.VALUES
                values.indexOf(values.find { it.id == pref } ?: default).coerceIn(0, values.size - 1)
            }

            private val textLabel: TextLabel<AdvancedOptionsScreen>
                get() = labels.first() as TextLabel

            override fun render(screen: AdvancedOptionsScreen, batch: SpriteBatch, shapeRenderer: ShapeRenderer) {
                if (textLabel.text.isEmpty()) {
                    updateText()
                }
                super.render(screen, batch, shapeRenderer)
            }

            override fun onLeftClick(xPercent: Float, yPercent: Float) {
                super.onLeftClick(xPercent, yPercent)
                index++
                if (index >= ModdingGame.VALUES.size)
                    index = 0

                persist()
                updateText()
            }

            override fun onRightClick(xPercent: Float, yPercent: Float) {
                super.onRightClick(xPercent, yPercent)
                index--
                if (index < 0)
                    index = ModdingGame.VALUES.size - 1

                persist()
                updateText()
            }

            init {
                Localization.addListener {
                    updateText()
                }
            }
        }.apply {
            this.addLabel(TextLabel(palette, this, this.stage).apply {
                this.isLocalizationKey = false
                this.text = ""
                this.textWrapping = false
                this.fontScaleMultiplier = 0.8f
            })

            this.location.set(screenX = padding,
                              screenY = padding * 6 + buttonHeight * 5,
                              screenWidth = buttonWidth,
                              screenHeight = buttonHeight * 2 + padding)
        }


        // Reload modding metadata
        reloadMetadataButton = object : Button<AdvancedOptionsScreen>(palette, centre, centre) {
            private val textLabel: TextLabel<AdvancedOptionsScreen>
                get() = labels.first() as TextLabel

            override fun onLeftClick(xPercent: Float, yPercent: Float) {
                super.onLeftClick(xPercent, yPercent)
                var success: Boolean = false
                val nano = measureNanoTime {
                    success = try {
                        SFXDatabase.data.loadModdingMetadata(true)
                    } catch (e: Exception) {
                        e.printStackTrace()
                        false
                    }
                    if (success) {
                        resetReloadMetadataButton()
                        textLabel.text = "screen.advOptions.modding.reloadMetadata.success"
                    } else {
                        resetReloadMetadataButton()
                        textLabel.text = "screen.advOptions.modding.reloadMetadata.fail"
                        textLabel.fontScaleMultiplier = 0.6f
                    }
                }
                Toolboks.LOGGER.info("Reloaded modding metadata ${if (!success) "un" else ""}successfully in ${nano / 1_000_000.0} ms")
            }

        }.apply {
            this.addLabel(TextLabel(palette, this, this.stage).apply {
                this.isLocalizationKey = true
                this.text = "screen.advOptions.modding.reloadMetadata"
                this.textWrapping = false
                this.fontScaleMultiplier = 0.8f
            })

            this.location.set(screenX = padding,
                              screenY = padding * 8 + buttonHeight * 7,
                              screenWidth = buttonWidth,
                              screenHeight = buttonHeight)
        }
        centre.elements += reloadMetadataButton

        // Open containing folder for modding metadata
        if (RHREfresh.CURRENT_OS != RHREfresh.OS.MACOS) {
            centre.elements += Button(palette, centre, centre).apply {
                val width = buttonWidth * 0.09f
                this.location.set(
                    screenX = padding * 0.5f - width,
                    screenY = padding * 8 + buttonHeight * 7,
                    screenWidth = width,
                    screenHeight = buttonHeight
                )
                this.addLabel(ImageLabel(palette, this, this.stage).apply {
                    renderType = ImageLabel.ImageRendering.ASPECT_RATIO
                    image = TextureRegion(AssetRegistry.get<Texture>("ui_icon_folder"))
                })
                this.leftClickAction = { _, _ ->
                    Desktop.getDesktop().open(SFXDatabase.CUSTOM_MODDING_METADATA_FOLDER.file())
                }
            }
        } else {

            centre.elements += Button(palette, centre, centre).apply {
                val width = buttonWidth * 0.09f
                this.location.set(
                    screenX = padding * 0.5f - width,
                    screenY = padding * 8 + buttonHeight * 7,
                    screenWidth = width,
                    screenHeight = buttonHeight
                )
                this.addLabel(ImageLabel(palette, this, this.stage).apply {
                    renderType = ImageLabel.ImageRendering.ASPECT_RATIO
                    image = TextureRegion(AssetRegistry.get<Texture>("ui_icon_clipboard"))
                })
                this.leftClickAction = { _, _ ->
                    Gdx.app.clipboard.contents = SFXDatabase.CUSTOM_MODDING_METADATA_FOLDER.path()
                }
            }
        }

        centre.elements += object : UIElement<AdvancedOptionsScreen>(centre, centre) {
            private val percentX: Float
                get() = (stage.camera.getInputX() - location.realX) / location.realWidth
            private var beginDraw = false
            private var completed = false
            private var timeSinceBeginDraw = 0f

            private fun drawLine(batch: SpriteBatch, progress: Float) {
                val circle = AssetRegistry.get<Texture>("ui_circle")
                val diameter = this.location.realHeight * 3f
                val smallDia = this.location.realHeight
                batch.draw(circle, this.location.realX, this.location.realY + this.location.realHeight / 2f - diameter / 2f, diameter, diameter)
                batch.draw(circle, this.location.realX + (this.location.realWidth * progress) - smallDia / 2f, this.location.realY, smallDia, smallDia)
                batch.fillRect(this.location.realX + diameter / 2f, this.location.realY, (this.location.realWidth * progress - diameter / 2f), this.location.realHeight)
            }

            override fun render(screen: AdvancedOptionsScreen, batch: SpriteBatch, shapeRenderer: ShapeRenderer) {
                batch.setColor(1f, 1f, 1f, 1f)
                drawLine(batch, 1f)
                batch.color = Color.ORANGE
                if (beginDraw) {
                    drawLine(batch, (percentX).coerceIn(0.005f, 1f))
                    timeSinceBeginDraw += Gdx.graphics.deltaTime
                    if (timeSinceBeginDraw in 0f..0.75f) {
                        val circle = AssetRegistry.get<Texture>("ui_circle")
                        val a = (timeSinceBeginDraw / 0.75f).coerceIn(0f, 1f)
                        val fullDiameter = this.location.realHeight * 3f
                        val diameter = fullDiameter * (1f - a) * 3f
                        batch.setColor(1f, 1f, 1f, (1f - a) * 0.6f)
                        batch.draw(circle, this.location.realX + fullDiameter / 2f - diameter / 2f, this.location.realY + this.location.realHeight / 2f - diameter / 2f, diameter, diameter)
                        batch.setColor(1f, 1f, 1f, 1f)
                    }
                } else if (completed) {
                    drawLine(batch, 1f)
                }
                batch.setColor(1f, 1f, 1f, 1f)
            }

            override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
                if (visible) {
                    if (isMouseOver() && !beginDraw) {
                        if (percentX in 0f..0.019f) {
                            beginDraw = true
                            timeSinceBeginDraw = 0f
                            completed = false
                            return true
                        }
                    } else {
                        val wasDrawing = beginDraw
                        beginDraw = false
                        if ((stage.camera.getInputX() - location.realX) >= location.realWidth - 1f) {
                            completed = true
                            Gdx.app.postRunnable {
                                main.screen = TransitionScreen(main, this@AdvancedOptionsScreen, LinePuzzleEndScreen(main), FadeOut(2f, Color.BLACK), FadeIn(1f, Color.BLACK))
                                AssetRegistry.get<Sound>("etc_sfx_record").play()
                            }
                        }
                        return wasDrawing
                    }
                    return false
                }
                return false
            }
            //Not implemented.
            override fun scrolled(p0: Float, p1: Float): Boolean {
                return false
            }
        }.apply {
            this.location.set(screenX = -0.02f,
                              screenY = -buttonHeight * 0.275f,
                              screenWidth = 1.02f,
                              screenHeight = buttonHeight * 0.2f)
        }

        // Change SFXDB branch (to be changed to a text select)
//        switchSFXDBButton = object : Button<AdvancedOptionsScreen>(palette, centre, centre) {
//            private val textLabel: TextLabel<AdvancedOptionsScreen>
//                get() = labels.first() as TextLabel
//
//            override fun onLeftClick(xPercent: Float, yPercent: Float) {
//                super.onLeftClick(xPercent, yPercent)
//                if (main.preferences.getBoolean(PreferenceKeys.ADVOPT_SFXDB_USE_DEV_BRANCH)) {
//                    //Switching to RELEASE
//                    main.preferences.putBoolean(PreferenceKeys.ADVOPT_SFXDB_USE_DEV_BRANCH, false)
//                    RHREfresh.DATABASE_BRANCH = RHREfresh.MASTER_DATABASE_BRANCH
//                    textLabel.text = Localization["screen.advOptions.sfxdb.updatePath", "RELEASE"]
//                    GitHelper.switchBranch("origin/"+RHREfresh.MASTER_DATABASE_BRANCH)
//                } else {
//                    //Switching to DEV
//                    main.preferences.putBoolean(PreferenceKeys.ADVOPT_SFXDB_USE_DEV_BRANCH, true)
//                    RHREfresh.DATABASE_BRANCH = RHREfresh.DEV_DATABASE_BRANCH
//                    textLabel.text = Localization["screen.advOptions.sfxdb.updatePath", "DEV"]
//                    GitHelper.switchBranch("origin/"+RHREfresh.DEV_DATABASE_BRANCH)
//                }
//                didChangeSfxDbPreferences = true
//            }
//        }.apply {
//            this.addLabel(TextLabel(palette, this, this.stage).apply {
//                this.isLocalizationKey = false
//                this.textWrapping = false
//                this.fontScaleMultiplier = 0.8f
//                this.text = if (main.preferences.getBoolean(PreferenceKeys.ADVOPT_SFXDB_USE_DEV_BRANCH)) {
//                    Localization["screen.advOptions.sfxdb.updatePath", "DEV"]
//                } else {
//                    Localization["screen.advOptions.sfxdb.updatePath", "RELEASE"]
//                }
//            })
//
//            this.location.set(screenX = 1f - (padding + buttonWidth),
//                screenY = padding * 7 + buttonHeight * 6,
//                screenWidth = buttonWidth,
//                screenHeight = buttonHeight*2)
//        }
//        centre.elements += switchSFXDBButton

        sfxDbBranchLabel = TextLabel(palette, centre, centre).apply {
            this.isLocalizationKey = false
            this.text = Localization["screen.advOptions.sfxdb.updatePath"]
            this.textWrapping = false
            this.fontScaleMultiplier = 0.85f
            this.textAlign = Align.top or Align.center
            this.location.set(screenX = 1f - (padding + buttonWidth),
                screenY = padding * 7 + buttonHeight * 6,
                screenWidth = buttonWidth,
                screenHeight = buttonHeight)
        }
        centre.elements += sfxDbBranchLabel

        switchSFXDBField = object: TextField<AdvancedOptionsScreen>(palette, centre, centre) {
            override fun onEnterPressed(): Boolean{
                super.onEnterPressed()
                if(this.text.isBlank()){
                    main.preferences.putString(PreferenceKeys.ADVOPT_SFXDB_CURRENT_BRANCH, RHREfresh.MASTER_DATABASE_BRANCH)
                    RHREfresh.DATABASE_BRANCH = RHREfresh.MASTER_DATABASE_BRANCH
                    GitHelper.switchBranch("origin/master")
                    sfxDbBranchLabel.text = Localization["screen.advOptions.sfxdb.updatePath.done"]
                    didChangeSfxDbPreferences = true
                } else{
                    //We attempt a switch to a new branch
                    try{
                        GitHelper.fetch(this.text)
                        GitHelper.switchBranch("origin/"+this.text)
                        main.preferences.putString(PreferenceKeys.ADVOPT_SFXDB_CURRENT_BRANCH, this.text)
                        RHREfresh.DATABASE_BRANCH = this.text
                        didChangeSfxDbPreferences = true
                        sfxDbBranchLabel.text = Localization["screen.advOptions.sfxdb.updatePath.done"]
                    } catch(e: Exception){
                        e.printStackTrace()
                        sfxDbBranchLabel.text = Localization["screen.advOptions.sfxdb.updatePath.error", this.text]
                    }
                }
                return true
            }
        }.apply {
            this.textWhenEmpty = "master"
            this.textWhenEmptyColor = Color.LIGHT_GRAY
            this.background = true
            this.visible = true
            this.location.set(screenX = 1f - (padding + buttonWidth),
                screenY = padding * 6 + buttonHeight * 5,
                screenWidth = buttonWidth,
                screenHeight = buttonHeight)
        }
        centre.elements += switchSFXDBField

        sfxDbWarningLabel = TextLabel(palette, centre, centre).apply {
            this.isLocalizationKey = true
            this.text = "screen.advOptions.sfxdb.updatePath.caution"
            this.textWrapping = false
            this.fontScaleMultiplier = 0.85f
            this.textAlign = Align.top or Align.center
            this.location.set(screenX = 1f - (padding + buttonWidth),
                screenY = padding * 5 + buttonHeight * 4,
                screenWidth = buttonWidth,
                screenHeight = buttonHeight)
        }
        centre.elements += sfxDbWarningLabel


        // Disable time stretching
        centre.elements += TrueCheckbox(palette, centre, centre).apply {
            this.checked = !main.settings.disableTimeStretching

            this.textLabel.apply {
                this.fontScaleMultiplier = fontScale * 0.9f
                this.isLocalizationKey = true
                this.textWrapping = false
                this.textAlign = Align.left
                this.text = "screen.info.disableTimeStretching"
            }

            this.tooltipTextIsLocalizationKey = true
            this.tooltipText = if (FFmpeg.isSupported) "screen.info.disableTimeStretching.tooltip" else "screen.info.disableTimeStretching.notSupported.tooltip"

            this.checkedStateChanged = {
                if (!main.settings.disableTimeStretching && !it) {
                    SoundCache.unloadAllDerivatives()
                }
                main.settings.disableTimeStretching = !it
                main.settings.persist()
                didChangeSettings = true
            }

            this.location.set(screenX = 1f - (padding + buttonWidth),
                screenY = padding * 8 + buttonHeight * 7,
                screenWidth = buttonWidth-padding-(buttonWidth * 0.085f),
                screenHeight = buttonHeight)
            this.enabled = FFmpeg.isSupported
        }
        // Select executable FFMPEG
        ffmpegExecutableButton = Button(palette, centre, centre).apply {

            this.location.set(screenX = 1f-(buttonWidth * 0.085f)-padding,
                screenY = padding * 8 + buttonHeight * 7,
                screenWidth = buttonWidth * 0.09f,
                screenHeight = buttonHeight)

            val clipboardLabel = ImageLabel(palette, this, this.stage).apply {
                renderType = ImageLabel.ImageRendering.ASPECT_RATIO
                if (preferences.getString(PreferenceKeys.SETTINGS_FFMPEG_LOCATION, "").isNotEmpty()) {
                    image = TextureRegion(AssetRegistry.get<Texture>("ui_icon_clipboard_pen"))
                } else {
                    image = TextureRegion(AssetRegistry.get<Texture>("ui_icon_clipboard"))
                }
            }
            this.addLabel(clipboardLabel)
            this.leftClickAction = { _, _ ->
                openFfmpegPicker()
            }
            this.rightClickAction = { _, _ ->
                preferences.putString(PreferenceKeys.SETTINGS_FFMPEG_LOCATION, "").flush()
                clipboardLabel.image = TextureRegion(AssetRegistry.get<Texture>("ui_icon_clipboard"))
                this.tooltipText = Localization["screen.info.advOpt.timeStretching.selectFfmpeg","[CYAN]${Localization["screen.info.advOpt.timeStretching.bundledFfmpeg"]}"]
            }
            this.tooltipTextIsLocalizationKey = false
            val ffmpegLocation = preferences.getString(PreferenceKeys.SETTINGS_FFMPEG_LOCATION, "")
            this.tooltipText = if (ffmpegLocation.isNotEmpty()) {
                Localization["screen.info.advOpt.timeStretching.selectFfmpeg", "[PINK]$ffmpegLocation"]
            } else {
                Localization["screen.info.advOpt.timeStretching.selectFfmpeg","[CYAN]${Localization["screen.info.advOpt.timeStretching.bundledFfmpeg"]}"]
            }
        }
        centre.elements += ffmpegExecutableButton

        updateLabels()
    }

    private fun updateLabels() {
        val ffmpegLocation = preferences.getString(PreferenceKeys.SETTINGS_FFMPEG_LOCATION, "")
        ffmpegExecutableButton.tooltipText = if (ffmpegLocation.isNotEmpty()) {
            Localization["screen.info.advOpt.timeStretching.selectFfmpeg", "[PINK]$ffmpegLocation"]
        } else {
            Localization["screen.info.advOpt.timeStretching.selectFfmpeg","[CYAN]${Localization["screen.info.advOpt.timeStretching.bundledFfmpeg"]}"]
        }

        val game = ModdingUtils.currentGame
        moddingGameWarningLabel.text = if (game.underdeveloped)
            "screen.advOptions.modding.gameSelected.warningUnderdeveloped"
        else
            "screen.advOptions.modding.gameSelected.warning"
        moddingGameLabel.text = Localization["screen.advOptions.modding.gameSelected.tickUnits",game.beatsToTickflowString(1f)]
    }

    override fun tickUpdate() {
    }

    override fun dispose() {
    }

    override fun renderUpdate() {
        super.renderUpdate()

        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE) && stage.backButton.visible && stage.backButton.enabled) {
            stage.onBackButtonClick()
        }

        seconds += Gdx.graphics.deltaTime * 2.5f
        stage.titleIcon.rotation = (MathUtils.sin(MathUtils.sin(seconds * 2)) + seconds * 0.4f) * -90f
    }

    override fun hide() {
        super.hide()

        // Analytics
        if (didChangeSettings) {
            preferences.flush()
            val map: Map<String, *> = preferences.get()
            AnalyticsHandler.track("Exit Advanced Options",
                                   mapOf(
                                           "settings" to PreferenceKeys.allAdvOptsKeys.associate {
                                               it.replace("advOpt_", "") to (map[it] ?: "null")
                                           } + ("advancedOptions" to map[PreferenceKeys.SETTINGS_ADVANCED_OPTIONS])
                                        ))
        }

        didChangeSettings = false
        didChangeSfxDbPreferences = false
    }

    override fun show() {
        super.show()
        seconds = 0f
        resetReloadMetadataButton()
    }

    private fun resetReloadMetadataButton() {
        (reloadMetadataButton.labels.first() as TextLabel).let {
            it.text = "screen.advOptions.modding.reloadMetadata"
            it.fontScaleMultiplier = 0.8f
        }
    }

    @Synchronized
    private fun openFfmpegPicker() {
        if (!isChooserOpen) {
            GlobalScope.launch {
                isChooserOpen = true
                val initialDirectory: File? = attemptRememberDirectory(main, PreferenceKeys.FILE_CHOOSER_LOAD) ?: getDefaultDirectory()
                val fileFilter = TinyFDWrapper.FileExtFilter(Localization["screen.info.advOpt.timeStretching.selectFfmpegFilter"])
                TinyFDWrapper.openFile(Localization["screen.open.fileChooserTitle"], initialDirectory, fileFilter) { file ->
                    isChooserOpen = false
                    if (file != null) {
                        (ffmpegExecutableButton.labels.first() as ImageLabel).image = TextureRegion(AssetRegistry.get<Texture>("ui_icon_clipboard_pen"))
                        ffmpegExecutableButton.tooltipText = Localization["screen.info.advOpt.timeStretching.selectFfmpeg","[PINK]${file.absolutePath}"]
                        preferences.putString(PreferenceKeys.SETTINGS_FFMPEG_LOCATION, file.absolutePath).flush()
                    }
                }
            }
        }
    }
}

class LinePuzzleEndScreen(main: RHREfreshApplication) : ToolboksScreen<RHREfreshApplication, LinePuzzleEndScreen>(main), HidesVersionText {

    override fun show() {
        super.show()
        Gdx.app.postRunnable {
            RemixRecovery.saveRemixInRecovery()
            Gdx.app.postRunnable {
                RHREfreshApplication.disableCloseWarning = true
                Gdx.app.exit()
            }
        }
    }

    override fun tickUpdate() {
    }

    override fun dispose() {
    }
}
