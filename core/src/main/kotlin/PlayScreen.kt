package ru.triplethall.mushroomhunt

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.ScreenAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.scenes.scene2d.Stage
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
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

    // ----------------------------
    // Логи
    // ----------------------------

    private lateinit var logWindow: Table
    private lateinit var logContent: Table
    private lateinit var logScroll: ScrollPane
    private lateinit var logButton: GameButton
    private lateinit var remainingLabel: Label
    private lateinit var turnLabel: Label
    private var hideMushroomDetails = false
    private var isPlayerTurn = true
    private lateinit var logBackground: Texture

    init {
        game.gameState.ingame = true
    }

    // Фон игровой сцены
    private val bg = Texture(Gdx.files.internal("main-menu1.png"))


    // ----------------------------
    // Показ игрового экрана
    // ----------------------------

    override fun show() {
        game.audio.playGame()
        Gdx.input.inputProcessor = stage // Оживляем кнопку



        // Основная панель с кнопками
        val root = Table()
        root.setFillParent(true)
        root.bottom().left()
        root.pad(16f)

        stage.addActor(root)

        // ----------------------------
        // Кнопки управления
        // ----------------------------

        val buttonsTable = Table()

        logButton = GameButton("Логи", game.skin)
        logButton.onClick = {
            logWindow.isVisible = !logWindow.isVisible
            if (logWindow.isVisible) {
                hideMushroomDetails = true
                updateLogInfo()
            }
        }

        // Кнопка опций
        val btnOptions = GameButton(Localization["game.options"], game.skin)

        btnOptions.onClick = {
            stage.addActor(InGameOptionsPopup(game.skin) {
                returnToMenu()
            })
        }

        buttonsTable.add(btnOptions)
            .height(45f)

        root.add(buttonsTable).left().row()
        val logButtonBar = Table().apply {
            setFillParent(true)
            bottom().right().pad(16f)
        }
        logButtonBar.add(logButton).width(110f).height(45f)
        stage.addActor(logButtonBar)


        // ----------------------------
        // Содержимое логов
        // ----------------------------

        logContent = Table()
        logContent.top().left()
        logScroll = ScrollPane(logContent, game.skin).apply {
            setScrollingDisabled(true, false)
            setFadeScrollBars(false)
        }


        // ----------------------------
        // Окно логов
        // ----------------------------

        logWindow = Table()
        logWindow.setFillParent(true)
        logWindow.align(Align.right).padRight(16f)
        logWindow.setTouchable(Touchable.childrenOnly)

        // Фон самой панели
        logBackground = createSolidTexture(
            0.05f, 0.05f, 0.05f, 0.96f
        )

        val windowContent = Table()

        windowContent.background = TextureRegionDrawable(
            TextureRegion(logBackground)
        )

        windowContent.pad(14f)

        // Заголовок
        val title = Label("Логи", game.skin)

        windowContent.add(title)
            .left()
            .expandX()

        windowContent.row()

        // Область с историей сообщений
        windowContent.row()
        remainingLabel = Label("", game.skin)
        windowContent.add(remainingLabel).left().padTop(12f).row()
        turnLabel = Label("", game.skin)
        windowContent.add(turnLabel).left().padTop(8f).row()
        windowContent.add(logScroll).width(300f).height(190f).padTop(10f)

        logWindow.add(windowContent)

        logWindow.isVisible = false


        // ----------------------------
        // Заголовки здоровья
        // ----------------------------

        val healthHeadings = Table().apply {
            setFillParent(true)
            top().left().right().pad(16f)

            add(Label(Localization["game.leshy"], game.skin))
                .left()
                .expandX()

            add(Label(Localization["game.player"], game.skin))
                .right()
        }

        stage.addActor(healthHeadings)


        // ----------------------------
        // Кнопка хода
        // ----------------------------

        val moveBar = Table()

        moveBar.setFillParent(true)
        moveBar.bottom().center().padBottom(24f)

        moveButton = GameButton(
            Localization["game.makeMove"],
            game.skin
        )

        moveButton.onClick = {
            makePlayerMove()
        }

        moveBar.add(moveButton)
            .width(240f)
            .height(64f)

        stage.addActor(moveBar)

        updateLogInfo()
        addLogEntry("В мешке: ${mushroomBag.describe()}")
        addLogEntry("Грибов осталось: ${mushroomBag.contents.size}")
        addLogEntry("Ход игрока")


        // Постоянная панель истории событий справа.
        stage.addActor(logWindow)

        Gdx.app.log(
            "MushroomBag",
            "Стартовый мешок: ${mushroomBag.describe()}"
        )
    }

    // ----------------------------
    // отображение названия гриба
    // ----------------------------

    private fun getMushroomName(mushroom: Mushroom?): String {
        return mushroom?.let {
            Localization[it.type.localizationKey]
        } ?: "Грибов больше нет"
    }


    // ----------------------------
    // Создание однотонной текстуры
    // ----------------------------

    private fun createSolidTexture(
        red: Float,
        green: Float,
        blue: Float,
        alpha: Float
    ): Texture {

        val pixmap = Pixmap(1, 1, Pixmap.Format.RGBA8888)

        pixmap.setColor(red, green, blue, alpha)
        pixmap.fill()

        val texture = Texture(pixmap)

        pixmap.dispose()

        return texture
    }


    // ----------------------------
    // Добавление записи в логи
    // ----------------------------

    // ----------------------------
    // Возврат в главное меню
    // ----------------------------

    private fun returnToMenu() {
        game.setScreen(MainMenuScreen(game))
        dispose()
    }


    // ----------------------------
    // Ход игрока
    // ----------------------------

    private fun makePlayerMove() {

        if (!moveButton.isVisible || moveButton.isDisabled) return

        isPlayerTurn = false

        val mushroom = mushroomBag.takeOne()
        addLogEntry("Игрок достал: ${getMushroomName(mushroom)}")

        updateLogInfo()
        addLogEntry("Грибов осталось: ${mushroomBag.contents.size}")
        addLogEntry("Ход Лешего")

        // Пока игровое действие игрока не добавлено:
        // нажатие только завершает его ход.
        moveButton.isVisible = false
        moveButton.isDisabled = true

        // Заглушка хода оппонента
        opponentTurnTask = Timer.schedule(object : Timer.Task() {

            override fun run() {
                val mushroom = mushroomBag.takeOne()
                addLogEntry("Леший достал: ${getMushroomName(mushroom)}")

                isPlayerTurn = true
                updateLogInfo()
                addLogEntry("Грибов осталось: ${mushroomBag.contents.size}")
                addLogEntry("Ход игрока")

                moveButton.isDisabled = false
                moveButton.isVisible = true
            }

        }, OPPONENT_TURN_DELAY_SECONDS)
    }

    private fun updateLogInfo() {
        val details = if (hideMushroomDetails) "" else "\n${mushroomBag.describe()}"
        remainingLabel.setText("Грибов осталось: ${mushroomBag.contents.size}$details")
        turnLabel.setText(if (isPlayerTurn) "Ход: игрок" else "Ход: Леший")
    }

    private fun addLogEntry(message: String) {
        val entry = Label(message, game.skin).apply { setWrap(true) }
        logContent.add(entry).width(280f).left().padBottom(8f).row()
        logContent.invalidateHierarchy()
        Gdx.app.postRunnable {
            logScroll.layout()
            logScroll.scrollPercentY = 1f
        }
    }


    // ----------------------------
    // Отрисовка
    // ----------------------------

    override fun render(delta: Float) {

        batch.projectionMatrix = stage.camera.combined

        batch.begin()

        batch.draw(
            bg,
            0f,
            0f,
            stage.viewport.worldWidth,
            stage.viewport.worldHeight
        )

        batch.end()

        drawHealthHearts()

        stage.act(delta)
        stage.draw()
    }


    // ----------------------------
    // Отрисовка здоровья
    // ----------------------------

    private fun drawHealthHearts() {

        val heartSize = 12f
        val heartStep = 28f

        val totalWidth =
            (player.maxHealth - 1) * heartStep + heartSize * 2f

        val y =
            stage.viewport.worldHeight - heartSize * 2f - 40f

        stage.viewport.apply()

        shapeRenderer.projectionMatrix = stage.camera.combined

        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled)

        drawHealthBar(
            16f,
            y,
            leshy.HP,
            leshy.maxHealth,
            heartStep,
            heartSize
        )

        drawHealthBar(
            stage.viewport.worldWidth - totalWidth - 16f,
            y,
            player.health,
            player.maxHealth,
            heartStep,
            heartSize
        )

        shapeRenderer.end()
    }


    private fun drawHealthBar(
        x: Float,
        y: Float,
        health: Int,
        maxHealth: Int,
        step: Float,
        size: Float
    ) {

        for (index in 0 until maxHealth) {

            shapeRenderer.color = if (index < health) {
                Color(0.88f, 0.12f, 0.16f, 1f)
            } else {
                Color(0.28f, 0.22f, 0.22f, 0.85f)
            }

            drawHeart(
                x + index * step,
                y,
                size
            )
        }
    }


    // ----------------------------
    // Форма сердца
    // ----------------------------

    private fun drawHeart(
        x: Float,
        y: Float,
        size: Float
    ) {

        shapeRenderer.triangle(
            x,
            y + size * 0.65f,
            x + size * 2f,
            y + size * 0.65f,
            x + size,
            y
        )

        shapeRenderer.circle(
            x + size * 0.55f,
            y + size * 0.65f,
            size * 0.5f
        )

        shapeRenderer.circle(
            x + size * 1.45f,
            y + size * 0.65f,
            size * 0.5f
        )
    }


    // ----------------------------
    // Изменение размера окна
    // ----------------------------

    override fun resize(width: Int, height: Int) {
        stage.viewport.update(width, height, true)
    }


    // ----------------------------
    // Освобождение ресурсов
    // ----------------------------

    override fun dispose() {

        opponentTurnTask?.cancel()

        stage.dispose()

        bg.dispose()
        logBackground.dispose()

        batch.dispose()
        shapeRenderer.dispose()
    }


    private companion object {
        const val OPPONENT_TURN_DELAY_SECONDS = 0.4f
    }
}
