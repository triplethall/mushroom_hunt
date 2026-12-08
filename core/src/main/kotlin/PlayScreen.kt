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
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Timer
import com.badlogic.gdx.utils.viewport.FitViewport




class PlayScreen(private val game: Main) : ScreenAdapter() {
    private val camera = OrthographicCamera()
    private val stage = Stage(FitViewport(900f, 450f, camera))
    private val batch = SpriteBatch()
    private val shapeRenderer = ShapeRenderer()
    private val player = Player()
    private var turnNumber = 1
    private val turnLog = mutableListOf<String>()
    private lateinit var logLabel: Label
    private lateinit var moveButton: GameButton
    private lateinit var logScrollPane: ScrollPane
    private var opponentTurnTask: Timer.Task? = null

    // Переменные для логов
    private var logsVisible = false
    private lateinit var btnLogs: GameButton
    private val logMessages = mutableListOf<String>()
    private val maxLogs = 5

    init {
        game.gameState.ingame = true
    }


//    Это у нас задник, который в главном меню
    private val bg = Texture(Gdx.files.internal("main-menu1.png"))


    // функция показа
    override fun show() {
        Gdx.input.inputProcessor = stage

        val root = Table()
        root.setFillParent(true)
        root.top().left()
        root.pad(16f)
        stage.addActor(root)

        val btnOptions = GameButton(Localization["game.options"], game.skin)
        btnOptions.onClick = { stage.addActor(InGameOptionsPopup(game.skin) { returnToMenu() }) }
        root.add(btnOptions)

        val moveBar = Table()
        moveBar.setFillParent(true)
        moveBar.bottom().center().padBottom(24f)
        moveButton = GameButton(Localization["game.makeMove"], game.skin)
        moveButton.onClick = { makePlayerMove() }
        moveBar.add(moveButton).width(240f).height(64f)
        stage.addActor(moveBar)

        val logStyle = Label.LabelStyle(game.skin.get(Label.LabelStyle::class.java)).apply {
            fontColor = Color.RED
        }
        logLabel = Label("", logStyle).apply { setWrap(true) }
        logScrollPane = ScrollPane(logLabel, game.skin).apply {
            setFadeScrollBars(false)
            setScrollingDisabled(true, false)
            isVisible = false
        }

        val rightColumn = Table()
        rightColumn.setFillParent(true)
        rightColumn.bottom().right().pad(16f)
        val logButton = GameButton(Localization["game.logs"], game.skin)
        logButton.onClick = {
            logScrollPane.isVisible = !logScrollPane.isVisible
            logButton.setText(Localization[if (logScrollPane.isVisible) "game.hideLogs" else "game.logs"])
        }
        rightColumn.add(logButton).width(180f).height(50f).right().row()
        rightColumn.add(logScrollPane).width(240f).height(250f).padTop(12f).right().bottom()
        stage.addActor(rightColumn)

        addLogEntry(Localization["game.turnPlayer"].format(turnNumber))

        btnLogs = GameButton(Localization["game.logs"], game.skin)

        // Кнопка закрытия — создаём один раз, добавляем на сцену, но скрываем
        val btnCloseLogs = GameButton("X", game.skin)
        btnCloseLogs.setSize(24f, 24f) // компактнее
        btnCloseLogs.setPosition(300f, stage.viewport.worldHeight - 35f)
        btnCloseLogs.isVisible = false // изначально скрыта
        btnCloseLogs.onClick = {
            logsVisible = false
            btnCloseLogs.isVisible = false
        }
        stage.addActor(btnCloseLogs)

        btnLogs.onClick = {
            logsVisible = !logsVisible
            btnCloseLogs.isVisible = logsVisible
        }

        root.add(btnOptions).padBottom(8f)
        root.row()
        root.add(btnLogs)

        addLog("Игра началась")
    }


    // добавляем окно логов
    fun addLog(message: String) {
        logMessages.add(message)
        if (logMessages.size > maxLogs) {
            logMessages.removeAt(0)
        }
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
        turnNumber++
        addLogEntry(Localization["game.turnOpponent"].format(turnNumber))

        // Заглушка хода оппонента. После короткой паузы очередь возвращается игроку.
        opponentTurnTask = Timer.schedule(object : Timer.Task() {
            override fun run() {
                turnNumber++
                addLogEntry(Localization["game.turnPlayer"].format(turnNumber))
                moveButton.isDisabled = false
                moveButton.isVisible = true
            }
        }, OPPONENT_TURN_DELAY_SECONDS)
    }

    private fun addLogEntry(entry: String) {
        turnLog.add(entry)
        logLabel.setText(turnLog.joinToString("\n"))
        logScrollPane.layout()
        logScrollPane.setScrollY(logScrollPane.maxY)
    }

    // тут я пока сам не понимаю, что такое, но по названию скорее всего рендер картинки
    override fun render(delta: Float) {
        batch.projectionMatrix = stage.camera.combined
        batch.begin()
        batch.draw(bg, 0f, 0f, 900f, 450f)
        batch.end()

        drawHealthHearts()

        stage.act(delta)
        stage.draw()

        if (logsVisible) {
            shapeRenderer.projectionMatrix = stage.camera.combined
            shapeRenderer.begin(ShapeRenderer.ShapeType.Filled)
            shapeRenderer.color = Color(0.1f, 0.1f, 0.12f, 0.85f)
            shapeRenderer.rect(10f, stage.viewport.worldHeight - 220f, 300f, 180f)
            shapeRenderer.end()

            // Текст
            batch.projectionMatrix = stage.camera.combined
            batch.begin()
            val font = game.skin.getFont("default-font")
            val startX = 20f
            var startY = stage.viewport.worldHeight - 60f
            val lineHeight = font.lineHeight + 4f

            font.draw(batch, Localization["game.logs.title"], startX, startY)
            startY -= lineHeight

            for (log in logMessages) {
                font.draw(batch, "- $log", startX, startY)
                startY -= lineHeight
            }
            batch.end()
        }
    }

    /** Рисует шкалу здоровья игрока в правом верхнем углу виртуального экрана. */
    private fun drawHealthHearts() {
        val heartSize = 12f
        val heartStep = 28f
        val totalWidth = (player.maxHealth - 1) * heartStep + heartSize * 2f
        val startX = stage.viewport.worldWidth - totalWidth - 16f
        val y = stage.viewport.worldHeight - heartSize * 2f - 16f

        stage.viewport.apply()
        shapeRenderer.projectionMatrix = stage.camera.combined
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled)
        for (index in 0 until player.maxHealth) {
            shapeRenderer.color = if (index < player.health) {
                Color(0.88f, 0.12f, 0.16f, 1f)
            } else {
                Color(0.28f, 0.22f, 0.22f, 0.85f)
            }
            drawHeart(startX + index * heartStep, y, heartSize)
        }
        shapeRenderer.end()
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
