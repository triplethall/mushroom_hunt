package ru.triplethall.mushroomhunt

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.ScreenAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.scenes.scene2d.Stage
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Timer
import com.badlogic.gdx.utils.viewport.FitViewport




class PlayScreen(private val game: Main) : ScreenAdapter() {
    private val camera = OrthographicCamera()
    private val stage = Stage(FitViewport(900f, 450f, camera))
    private val batch = SpriteBatch()
    private val shapeRenderer = ShapeRenderer()
    private val player = Player()
    private val leshy = Opponent()
    private val mushroomBag = MushroomBag.createInitial()
    private lateinit var moveButton: GameButton
    private var opponentTurnTask: Timer.Task? = null

    init {
        game.gameState.ingame = true
    }


//    Это у нас задник, который в главном меню
    private val bg = Texture(Gdx.files.internal("main-menu1.png"))


    // функция показа
    override fun show() {
        game.audio.playGame()
        Gdx.input.inputProcessor = stage // Оживляем кнопку

        val root = Table()
        root.setFillParent(true)
        // -------------
        root.bottom().left()
        root.pad(16f) // внешний отступ от слова padded
        // Тут мы делаем положение и отступ кнопки возврата в меню
        stage.addActor(root) // Добавили кноаку полностью


        val btnOptions = GameButton(Localization["game.options"], game.skin)
        btnOptions.onClick = { stage.addActor(InGameOptionsPopup(game.skin) { returnToMenu() }) }
        root.add(btnOptions)

        val healthHeadings = Table().apply {
            setFillParent(true)
            top().left().right().pad(16f)
            add(Label(Localization["game.leshy"], game.skin)).left().expandX()
            add(Label(Localization["game.player"], game.skin)).right()
        }
        stage.addActor(healthHeadings)

        val moveBar = Table()
        moveBar.setFillParent(true)
        moveBar.bottom().center().padBottom(24f)
        moveButton = GameButton(Localization["game.makeMove"], game.skin)
        moveButton.onClick = { makePlayerMove() }
        moveBar.add(moveButton).width(240f).height(64f)
        stage.addActor(moveBar)

        Gdx.app.log("MushroomBag", "Стартовый мешок: ${mushroomBag.describe()}")
    }

    private fun returnToMenu() {
        game.setScreen(MainMenuScreen(game))
        dispose()
    }

    /** Выполняет ход игрока и заглушку автоматического хода оппонента. */
    private fun makePlayerMove() {
        if (!moveButton.isVisible || moveButton.isDisabled) return

        // Пока игровое действие игрока не добавлено: нажатие только завершает его ход.
        moveButton.isVisible = false
        moveButton.isDisabled = true
        // Заглушка хода оппонента. После короткой паузы очередь возвращается игроку.
        opponentTurnTask = Timer.schedule(object : Timer.Task() {
            override fun run() {
                moveButton.isDisabled = false
                moveButton.isVisible = true
            }
        }, OPPONENT_TURN_DELAY_SECONDS)
    }

    // тут я пока сам не понимаю, что такое, но по названию скорее всего рендер картинки
    override fun render(delta: Float) {
        batch.projectionMatrix = stage.camera.combined
        batch.begin()
        batch.draw(bg, 0f, 0f, stage.viewport.worldWidth, stage.viewport.worldHeight)
        batch.end()

        drawHealthHearts()

        stage.act(delta)
        stage.draw()
    }

    /** Рисует шкалы здоровья лешего слева и игрока справа. */
    private fun drawHealthHearts() {
        val heartSize = 12f
        val heartStep = 28f
        val totalWidth = (player.maxHealth - 1) * heartStep + heartSize * 2f
        val y = stage.viewport.worldHeight - heartSize * 2f - 40f

        stage.viewport.apply()
        shapeRenderer.projectionMatrix = stage.camera.combined
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled)
        drawHealthBar(16f, y, leshy.HP, leshy.maxHealth, heartStep, heartSize)
        drawHealthBar(stage.viewport.worldWidth - totalWidth - 16f, y, player.health, player.maxHealth, heartStep, heartSize)
        shapeRenderer.end()
    }

    private fun drawHealthBar(x: Float, y: Float, health: Int, maxHealth: Int, step: Float, size: Float) {
        for (index in 0 until maxHealth) {
            shapeRenderer.color = if (index < health) {
                Color(0.88f, 0.12f, 0.16f, 1f)
            } else {
                Color(0.28f, 0.22f, 0.22f, 0.85f)
            }
            drawHeart(x + index * step, y, size)
        }
    }

    /** Простая векторная форма сердца: два круглых лепестка и нижний кончик. */
    private fun drawHeart(x: Float, y: Float, size: Float) {
        shapeRenderer.triangle(
            x, y + size * 0.65f,
            x + size * 2f, y + size * 0.65f,
            x + size, y
        )
        shapeRenderer.circle(x + size * 0.55f, y + size * 0.65f, size * 0.5f)
        shapeRenderer.circle(x + size * 1.45f, y + size * 0.65f, size * 0.5f)
    }

    override fun resize(width: Int, height: Int) = stage.viewport.update(width, height, true)

    override fun dispose() {
        opponentTurnTask?.cancel()
        stage.dispose()
        bg.dispose()
        batch.dispose()
        shapeRenderer.dispose()
    }

    private companion object {
        const val OPPONENT_TURN_DELAY_SECONDS = 0.4f
    }

}
