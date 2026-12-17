// MainMenuScreen.kt — экран главного меню.
// ScreenAdapter — «экран» libGDX с пустыми методами по умолчанию:
// переопределяем только то, что нужно (show/render/dispose...).
package ru.triplethall.mushroomhunt

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.ScreenAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.scenes.scene2d.Stage
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.viewport.FitViewport
import kotlin.math.hypot
import kotlin.random.Random

class MainMenuScreen(private val game: Main) : ScreenAdapter() {

    // Camera — «глаз» сцены: решает, какую часть мира видим.
    private val camera = OrthographicCamera()

    // Stage — сцена: держит актёров (кнопки, попапы), ловит ввод, анимирует.
    // FitViewport(900, 450) — виртуальный размер экрана 900x450.
    // Реальный экран может быть любым: viewport сам масштабирует картинку,
    // сохраняя пропорции (лишнее — чёрные полосы). Игра всегда в координатах 900x450.
    private val stage = Stage(FitViewport(900f, 450f, camera))

    // root — корневая таблица, раскладывает кнопки по центру экрана.
    private val root = Table()

    // SpriteBatch — «пушистый художник»: умеет быстро рисовать текстуры на экран.
    // Нужен для фона (фон — обычная картинка, не актёр сцены).
    private val batch = SpriteBatch()

    // ─── Слои фона (черновой main-menu1.png больше не используется) ───
    // Порядок отрисовки в render(): звёзды → 2.png → туман → кнопки (Stage).
    // Слой 2: картинка с прозрачным небом, тянем на весь виртуальный экран 900x450.
    private val bgImg = Texture(Gdx.files.internal("menu_bg/2.png"))

    // Мягкая белая «клякса» с радиальным градиентом: из неё делаем и звёзды, и туман.
    // Генерируется ОДИН раз через Pixmap — в render() никаких new (см. AGENTS.md).
    private val softDot = makeSoftDot(64)

    // Переиспользуемый цвет-тинт: мутация поля вместо создания Color в кадре.
    private val tint = Color()

    private companion object {
        const val STAR_COUNT = 140
        const val SKY_CX = 450f   // центр вращения «неба» (верхняя часть экрана 900x450)
        const val SKY_CY = 430f
        const val FOG_COUNT = 10
        const val FOG_SPAN = 2100f  // ширина зоны движения тумана (с запасом за краями)
    }

    // Слой 1: звёзды. Каждая — точка на своей орбите вокруг SKY_CX/SKY_CY:
    // всё небо целиком медленно вращается. Данные в FloatArray, чтобы в кадре
    // не аллоцировать ничего (правило «никакого new в render»).
    private val starAngle = FloatArray(STAR_COUNT)   // текущий угол на орбите
    private val starRadius = FloatArray(STAR_COUNT)  // радиус орбиты
    private val starSpeed = FloatArray(STAR_COUNT)   // угловая скорость, рад/с
    private val starSize = FloatArray(STAR_COUNT)
    private val starAlpha = FloatArray(STAR_COUNT)

    // Слой 3: туман — фактурные «клубы» (makeFogPuff), стелятся по низу и плывут вбок,
    // слегка «дыша» вверх-вниз.
    private val fogTexture = makeFogPuff(128)
    private val fogX = FloatArray(FOG_COUNT)
    private val fogY = FloatArray(FOG_COUNT)
    private val fogSpeed = FloatArray(FOG_COUNT)
    private val fogScale = FloatArray(FOG_COUNT)
    private val fogPhase = FloatArray(FOG_COUNT)
    private val fogAlpha = FloatArray(FOG_COUNT)

    init {
        for (i in 0 until STAR_COUNT) {
            starAngle[i] = Random.nextFloat() * MathUtils.PI2
            starRadius[i] = 60f + Random.nextFloat() * 520f
            starSpeed[i] = 0.02f + Random.nextFloat() * 0.05f
            starSize[i] = 0.8f + Random.nextFloat() * 2.2f
            starAlpha[i] = 0.35f + Random.nextFloat() * 0.65f
        }
        for (i in 0 until FOG_COUNT) {
            fogX[i] = Random.nextFloat() * FOG_SPAN
            fogY[i] = Random.nextFloat() * 160f
            fogSpeed[i] = 8f + Random.nextFloat() * 18f
            fogScale[i] = 1.2f + Random.nextFloat() * 1.6f
            fogPhase[i] = Random.nextFloat() * MathUtils.PI2
            fogAlpha[i] = 0.28f + Random.nextFloat() * 0.22f
        }
    }

    /**
     * «Клуб» тумана для слоя 3: несимметричная клякса из нескольких
     * смещённых радиальных градиентов — объёмная и фактурная, в отличие
     * от идеально круглой softDot. Генерируется один раз в init.
     */
    private fun makeFogPuff(size: Int): Texture {
        val pixmap = Pixmap(size, size, Pixmap.Format.RGBA8888)
        val half = size / 2f
        // центральный большой + несколько мелких «лепестков» сбоку/сверху
        val lobes = arrayOf(
            floatArrayOf(half, half, 0.42f, 1.00f),          // x, y, радиус-фактор, яркость
            floatArrayOf(half * 0.6f, half * 1.25f, 0.30f, 0.85f),
            floatArrayOf(half * 1.4f, half * 1.1f, 0.26f, 0.80f),
            floatArrayOf(half * 1.25f, half * 0.7f, 0.22f, 0.70f),
            floatArrayOf(half * 0.75f, half * 0.65f, 0.20f, 0.65f)
        )
        for (y in 0 until size) {
            for (x in 0 until size) {
                var sum = 0f
                for (lobe in lobes) {
                    val d = hypot(x - lobe[0], y - lobe[1]) / (lobe[2] * half)
                    if (d < 1f) sum += (1f - d) * (1f - d) * lobe[3]
                }
                pixmap.setColor(1f, 1f, 1f, sum.coerceIn(0f, 1f))
                pixmap.drawPixel(x, y)
            }
        }
        val tex = Texture(pixmap)
        pixmap.dispose()
        return tex
    }

    /** Одна мягкая белая точка: радиальный градиент, непрозрачный центр → прозрачные края. */
    private fun makeSoftDot(dotSize: Int): Texture {
        val pixmap = Pixmap(dotSize, dotSize, Pixmap.Format.RGBA8888)
        for (y in 0 until dotSize) {
            for (x in 0 until dotSize) {
                val d = hypot(x - dotSize / 2f + 0.5f, y - dotSize / 2f + 0.5f) / (dotSize / 2f)
                val a = (1f - d).coerceIn(0f, 1f)
                pixmap.setColor(1f, 1f, 1f, a * a) // квадрат альфы — мягче края
                pixmap.drawPixel(x, y)
            }
        }
        val tex = Texture(pixmap)
        pixmap.dispose()
        return tex
    }

    // show() вызывается ОДИН раз при появлении экрана. Строим меню здесь.
    override fun show() {
        game.audio.playMenu()
        // ГЛАВНАЯ ГРАБЛЯ libGDX: сцена сама ввод НЕ получает.
        // Пока мы не сказали «ввод идёт в stage» — кнопки мёртвые.
        Gdx.input.inputProcessor = stage

        // setFillParent(true) — таблица занимает весь экран.
        root.setFillParent(true)
        stage.addActor(root) // и добавляем её на сцену первой (фон для кнопок)

        // Кнопки создаём из локализованных подписей.
        // Текст НЕ хардкодим, а берём из словаря локализации по ключу:
        // Localization["menu.play"] вернёт "НОВАЯ ИГРА" или "NEW GAME" — смотря
        // какой язык выбрали в настройках. Все строки игры живут в
        // assets/i18n/bundle*.properties — см. Localization.kt.
        val btnPlay = GameButton(Localization["menu.play"], game.skin, "menuPlay")
        val btnRules = GameButton(Localization["menu.rules"], game.skin, "menuRules")
        val btnSettings = GameButton(Localization["menu.settings"], game.skin, "menuSettings")
        val btnExit = GameButton(Localization["menu.exit"], game.skin, "menuExit")
        val btnContinueGame = GameButton(Localization["menu.ContinueGame"], game.skin, "menuContinue")

        // Добавляем свойства кнопкам: пока игры нет — «Продолжить» всегда видна,
        // но полупрозрачна и некликабельна (disabled).
        btnContinueGame.touchable = Touchable.disabled
        if (game.gameState.ingame) {
            btnContinueGame.touchable = Touchable.enabled
        } else {
            btnContinueGame.color.a = 0.4f // визуально «приглушена»
        }


        // Каждой кнопке — СВОЙ класс-действие (отдельный файл *Action.kt).
        // Меню только знакомит кнопку с действием; сама логика живёт в тех файлах.
        // Хочешь поменять поведение кнопки — иди в ЕЁ файл, сюда не лезь.
        btnPlay.onClick = { if (!isPopupOpen()) PlayAction(game, stage).run() }
        btnRules.onClick = { if (!isPopupOpen()) RulesAction(game, stage).run() }
        btnSettings.onClick = { if (!isPopupOpen()) SettingsAction(game, stage).run() }
        btnExit.onClick = { if (!isPopupOpen()) ExitAction(game, stage).run() }
        // Дополнительная защита от клика по disabled-кнопке поверх touchable.
        btnContinueGame.onClick = { if (game.gameState.ingame && !isPopupOpen()) ContinueGameAction(game, stage).run() }



        // Раскладка: add(...) кладёт кнопку в ячейку, pad — отступы вокруг,
        // row() — перенос строки (следующая кнопка ниже), итого вертикальный столбик.

        val column = Table()

        // Если текущая игровая сессия есть, продолжение стоит первым пунктом.
        column.add(btnContinueGame).width(250f).height(60f).pad(6f).row()
        column.add(btnPlay).width(250f).height(60f).pad(6f).row()
        column.add(btnRules).width(250f).height(60f).pad(6f).row()
        column.add(btnSettings).width(250f).height(60f).pad(6f).row()
        column.add(btnExit).width(250f).height(60f).pad(6f).row()

        root.add(column).expand().left().padLeft(55f)
    }

    /** Не запускаем действие меню, пока на сцене открыт хотя бы один попап. */
    private fun isPopupOpen(): Boolean = stage.actors.any { actor ->
        actor is RulesPopup || actor is SettingsPopup || actor is ExitConfirmPopup || actor is InfoPopup
    }

    // render(delta) вызывается КАЖДЫЙ КАДР. delta = секунд с прошлого кадра.
    // Порядок рисования = порядок вызовов: звёзды → 2.png → туман → сцена (кнопки).
    private var time = 0f // накопленное время для анимации фона

    override fun render(delta: Float) {
        time += delta
        // Фон рисуем в тех же виртуальных координатах 900x450, что и Stage:
        // подключаем матрицу камеры вьюпорта (раньше фон рисовался в пикселях окна).
        batch.projectionMatrix = camera.combined
        batch.begin()                // begin/end — рамка: между ними только рисование
        drawStars(time)
        batch.draw(bgImg, 0f, 0f, 900f, 450f)
        drawFog(time)
        batch.end()

        stage.act(delta) // act: сцена проживает кадр — анимации, таймеры, действия (fadeIn и т.п.)
        stage.draw()     // draw: сцена рисует всех своих актёров (кнопки, попапы)
    }

    // resize вызывается при изменении размера окна. Пересчитываем viewport,
    // true = центрировать камеру (иначе картинка съедет).
    override fun resize(width: Int, height: Int) = stage.viewport.update(width, height, true)

    /** Слой 1: звёзды, вращающиеся по орбитам вокруг точки неба. */
    private fun drawStars(time: Float) {
        for (i in 0 until STAR_COUNT) {
            val a = starAngle[i] + time * starSpeed[i]
            val x = SKY_CX + MathUtils.cos(a) * starRadius[i]
            val y = SKY_CY + MathUtils.sin(a) * starRadius[i]
            // мерцание: альфа слегка «дышит» у каждой звезды
            val twinkle = 0.75f + 0.25f * MathUtils.sin(time * 2f + i)
            tint.set(1f, 1f, 1f, starAlpha[i] * twinkle)
            batch.setColor(tint)
            val s = starSize[i]
            batch.draw(softDot, x - s, y - s, s * 2f, s * 2f)
        }
        batch.setColor(1f, 1f, 1f, 1f)
    }

    /** Слой 3: туман — фактурные полупрозрачные клубы, стелящиеся по низу. */
    private fun drawFog(time: Float) {
        for (i in 0 until FOG_COUNT) {
            val x = (fogX[i] + time * fogSpeed[i]).mod(FOG_SPAN) - (FOG_SPAN - 900f) / 2f
            // нижние клубы (fogY мал) — плотнее и крупнее, верхние — прозрачнее:
            // так туман «стелется», а не висит ровной полосой
            val heightFactor = 1f - fogY[i] / 160f
            val alpha = fogAlpha[i] * (0.5f + 0.5f * heightFactor)
            val y = fogY[i] + MathUtils.sin(time * 0.5f + fogPhase[i]) * 16f
            tint.set(1f, 1f, 1f, alpha)
            batch.setColor(tint)
            val s = 160f * fogScale[i]
            batch.draw(
                fogTexture, x - s, y - s * 0.7f, s * 2f, s * 1.4f
            ) // приплюснутый по вертикали — облако, а не шар
        }
        batch.setColor(1f, 1f, 1f, 1f)
    }

    // Пустые, но обязаны быть у контракта Screen (ScreenAdapter закрыл их за нас).
    override fun hide() {}
    override fun pause() {}   // сворачивание приложения (мобильные)
    override fun resume() {}  // возврат из свёрнутого

    // dispose = прибраться при уходе с экрана. Кто создал ресурс — тот удаляет.
    override fun dispose() {
        stage.dispose()
        bgImg.dispose()
        softDot.dispose()
        fogTexture.dispose()
        batch.dispose()
    }
}
