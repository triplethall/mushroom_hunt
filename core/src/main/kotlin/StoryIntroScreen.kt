package ru.triplethall.mushroomhunt

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.ScreenAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.NinePatch
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.scenes.scene2d.Stage
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.viewport.FitViewport

/** История перед началом новой игры. Нажатие на экран открывает следующий фрагмент. */
class StoryIntroScreen(private val game: Main) : ScreenAdapter() {
    private val camera = OrthographicCamera()
    private val stage = Stage(FitViewport(VIRTUAL_WIDTH, VIRTUAL_HEIGHT, camera))
    private val batch = SpriteBatch()
    private val previousArrowTexture = loadArrow("intro/arrow-left.png")
    private val nextArrowTexture = loadArrow("intro/arrow-right.png")
    private val storyPages = (1..STORY_PAGE_COUNT).map { Localization["intro.story.$it"] }
    private var background = loadBackground(0)
    private var outgoingBackground: Texture? = null
    private var backgroundFade = 1f
    private var backgroundFadeSeconds = BACKGROUND_FADE_SECONDS
    private lateinit var softPanelTexture: Texture
    private var pageIndex = 0
    private lateinit var storyLabel: Label
    private lateinit var previousButton: ImageButton
    private lateinit var nextButton: ImageButton
    private lateinit var startButton: GameButton

    override fun show() {
        Gdx.input.inputProcessor = stage

        val root = Table().apply {
            setFillParent(true)
            bottom()
            background(game.skin.newDrawable("white", 0.02f, 0.025f, 0.035f, 0.24f))
        }

        val textPanel = Table(game.skin).apply {
            background(createSoftPanel())
        }
        val storyStyle = Label.LabelStyle(game.skin.get(Label.LabelStyle::class.java)).apply {
            fontColor = Color(0.96f, 0.93f, 0.86f, 1f)
        }
        storyLabel = Label(storyPages[pageIndex], storyStyle).apply {
            setWrap(true)
            setAlignment(Align.center)
        }
        previousButton = createArrowButton(previousArrowTexture) { showPreviousPage() }
        nextButton = createArrowButton(nextArrowTexture) { showNextPage() }
        startButton = GameButton(Localization["intro.start"], game.skin).apply {
            onClick = { startGame() }
        }

        textPanel.add(storyLabel).width(CARD_TEXT_WIDTH)
            .pad(PANEL_VERTICAL_PADDING, PANEL_HORIZONTAL_PADDING, PANEL_VERTICAL_PADDING, PANEL_HORIZONTAL_PADDING)

        val content = Table().apply { center() }
        content.add(textPanel).center().row()

        val navigation = Table()
        navigation.add(previousButton).size(ARROW_BUTTON_SIZE).padRight(ARROW_GAP)
        navigation.add(content).center()
        navigation.add(nextButton).size(ARROW_BUTTON_SIZE).padLeft(ARROW_GAP)

        root.add(navigation).center().padBottom(STORY_CONTENT_BOTTOM_PADDING)

        val startButtonLayer = Table().apply {
            setFillParent(true)
            center()
        }
        startButtonLayer.add(startButton).width(BUTTON_WIDTH).height(BUTTON_HEIGHT)

        stage.addActor(root)
        stage.addActor(startButtonLayer)
        updateNavigation()
    }

    private fun showNextPage() {
        if (pageIndex < storyPages.lastIndex) changePage(pageIndex + 1)
    }

    private fun showPreviousPage() {
        if (pageIndex > 0) changePage(pageIndex - 1)
    }

    private fun changePage(newIndex: Int) {
        outgoingBackground?.dispose()
        outgoingBackground = background
        pageIndex = newIndex
        background = loadBackground(pageIndex)
        backgroundFade = 0f
        backgroundFadeSeconds = if (pageIndex == LESHY_REVEAL_PAGE) {
            LESHY_REVEAL_SECONDS
        } else {
            BACKGROUND_FADE_SECONDS
        }
        storyLabel.setText(storyPages[pageIndex])
        updateNavigation()
    }

    private fun startGame() {
        game.setScreen(PlayIntroScreen(game))
        dispose()
    }

    private fun updateNavigation() {
        previousButton.isDisabled = pageIndex == 0
        previousButton.color.a = if (pageIndex == 0) DISABLED_ARROW_ALPHA else 1f
        nextButton.isDisabled = pageIndex == storyPages.lastIndex
        nextButton.color.a = if (pageIndex == storyPages.lastIndex) DISABLED_ARROW_ALPHA else 1f
        startButton.isVisible = pageIndex == storyPages.lastIndex
    }

    override fun render(delta: Float) {
        stage.viewport.apply()
        batch.projectionMatrix = stage.camera.combined
        batch.begin()
        if (backgroundFade < 1f) {
            backgroundFade = (backgroundFade + delta / backgroundFadeSeconds).coerceAtMost(1f)
            drawBackground(outgoingBackground ?: background, 1f)
            drawBackground(background, backgroundFade)
            if (backgroundFade >= 1f) {
                outgoingBackground?.dispose()
                outgoingBackground = null
            }
        } else {
            drawBackground(background, 1f)
        }
        batch.end()

        stage.act(delta)
        stage.draw()
    }

    /** Заполняет виртуальный экран без искажения пропорций, обрезая верх и низ. */
    private fun drawBackground(texture: Texture, alpha: Float) {
        val sourceHeight = (texture.width * VIRTUAL_HEIGHT / VIRTUAL_WIDTH)
            .toInt().coerceAtMost(texture.height)
        val sourceY = (texture.height - sourceHeight) / 2
        batch.setColor(1f, 1f, 1f, alpha)
        batch.draw(
            texture,
            0f, 0f, VIRTUAL_WIDTH, VIRTUAL_HEIGHT,
            0, sourceY, texture.width, sourceHeight,
            false, false
        )
        batch.setColor(Color.WHITE)
    }

    private fun loadBackground(index: Int): Texture = Texture(
        Gdx.files.internal(BACKGROUND_PATHS[index])
    ).apply {
        setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
    }

    private fun loadArrow(path: String): Texture = Texture(Gdx.files.internal(path)).apply {
        setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
    }

    private fun createArrowButton(texture: Texture, onClick: () -> Unit): ImageButton =
        ImageButton(TextureRegionDrawable(TextureRegion(texture))).apply {
            // Сохраняем пропорции вытянутого PNG внутри квадратной области нажатия.
            imageCell.size(ARROW_IMAGE_WIDTH, ARROW_IMAGE_HEIGHT)
            addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    if (!isDisabled) {
                        game.audio.playNavigationClick()
                        onClick()
                    }
                }
            })
        }

    /** Панелька для текста на скринах */
    private fun createSoftPanel(): NinePatchDrawable {
        val pixmap = Pixmap(PANEL_TEXTURE_SIZE, PANEL_TEXTURE_SIZE, Pixmap.Format.RGBA8888)
        for (y in 0 until PANEL_TEXTURE_SIZE) {
            for (x in 0 until PANEL_TEXTURE_SIZE) {
                val edgeDistance = minOf(x, y, PANEL_TEXTURE_SIZE - 1 - x, PANEL_TEXTURE_SIZE - 1 - y)
                val normalized = (edgeDistance / PANEL_FEATHER_PIXELS).coerceIn(0f, 1f)
                val smoothAlpha = normalized * normalized * (3f - 2f * normalized)
                pixmap.setColor(0.012f, 0.01f, 0.008f, PANEL_MAX_ALPHA * smoothAlpha)
                pixmap.drawPixel(x, y)
            }
        }

        softPanelTexture = Texture(pixmap).apply {
            setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        }
        pixmap.dispose()
        return NinePatchDrawable(
            NinePatch(softPanelTexture, PANEL_PATCH_SIZE, PANEL_PATCH_SIZE, PANEL_PATCH_SIZE, PANEL_PATCH_SIZE)
        )
    }

    override fun resize(width: Int, height: Int) = stage.viewport.update(width, height, true)

    override fun dispose() {
        stage.dispose()
        batch.dispose()
        previousArrowTexture.dispose()
        nextArrowTexture.dispose()
        background.dispose()
        outgoingBackground?.dispose()
        if (::softPanelTexture.isInitialized) softPanelTexture.dispose()
    }

    private companion object {
        const val VIRTUAL_WIDTH = 900f
        const val VIRTUAL_HEIGHT = 450f
        const val CARD_TEXT_WIDTH = 680f
        const val PANEL_HORIZONTAL_PADDING = 18f
        const val PANEL_VERTICAL_PADDING = 8f
        const val BUTTON_WIDTH = 200f
        const val BUTTON_HEIGHT = 48f
        const val ARROW_BUTTON_SIZE = 60f
        const val ARROW_IMAGE_WIDTH = 30f
        const val ARROW_IMAGE_HEIGHT = 60f
        const val ARROW_GAP = 12f
        const val STORY_CONTENT_BOTTOM_PADDING = 18f
        const val DISABLED_ARROW_ALPHA = 0.4f
        const val STORY_PAGE_COUNT = 5
        const val LESHY_REVEAL_PAGE = 1
        const val LESHY_REVEAL_SECONDS = 2f
        const val BACKGROUND_FADE_SECONDS = 0.55f
        const val PANEL_TEXTURE_SIZE = 64
        const val PANEL_PATCH_SIZE = 24
        const val PANEL_FEATHER_PIXELS = 20f
        const val PANEL_MAX_ALPHA = 0.64f
        val BACKGROUND_PATHS = listOf(
            "intro/01_forest_path.png",
            "intro/02_leshy_between_trees.png",
            "intro/03_running_forest.png",
            "intro/04_leshy_at_fire_mist.png",
            "intro/05_mushroom_sack_mist.png"
        )
    }
}
