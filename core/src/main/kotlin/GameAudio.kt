package ru.triplethall.mushroomhunt

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Music
import com.badlogic.gdx.audio.Sound
import com.badlogic.gdx.utils.Disposable
import kotlin.random.Random

/** Plays ambience playlists and context-specific UI sounds. */
class GameAudio : Disposable {
    private val tracks: List<Music> = TRACK_PATHS.map { path ->
        Gdx.audio.newMusic(Gdx.files.internal(path))
    }
    private val menuButtonClick = Gdx.audio.newSound(Gdx.files.internal(MENU_BUTTON_CLICK_PATH))
    private val gameButtonClick = Gdx.audio.newSound(Gdx.files.internal(GAME_BUTTON_CLICK_PATH))
    private val navigationClick = Gdx.audio.newSound(Gdx.files.internal(NAVIGATION_CLICK_PATH))

    var volume: Float = DEFAULT_VOLUME
        private set

    var isMuted: Boolean = false
        private set

    private var activeTrack = NO_TRACK
    private var previousTrack = NO_TRACK
    private var lastMenuTrack = NO_TRACK
    private var lastGameTrack = NO_TRACK
    private var fadeElapsed = FADE_SECONDS
    private var gameContext = false

    fun playMenu() {
        gameContext = false
        val next = chooseTrack(MENU_TRACKS, lastMenuTrack)
        lastMenuTrack = next
        switchTo(next)
    }

    fun playGame() {
        gameContext = true
        val next = chooseTrack(GAME_TRACKS, lastGameTrack)
        lastGameTrack = next
        switchTo(next)
    }

    fun setVolume(value: Float) {
        volume = value.coerceIn(0f, 1f)
        updateTrackVolumes()
    }

    fun setMuted(muted: Boolean) {
        isMuted = muted
        updateTrackVolumes()
    }

    fun playButtonClick() {
        if (isMuted || volume <= 0f) return
        val sound = if (gameContext) gameButtonClick else menuButtonClick
        sound.play(volume * BUTTON_CLICK_VOLUME)
    }

    fun playNavigationClick() {
        if (!isMuted && volume > 0f) navigationClick.play(volume * NAVIGATION_CLICK_VOLUME)
    }

    fun update(delta: Float) {
        if (fadeElapsed < FADE_SECONDS) {
            fadeElapsed = (fadeElapsed + delta).coerceAtMost(FADE_SECONDS)
            if (fadeElapsed >= FADE_SECONDS && previousTrack != NO_TRACK) {
                tracks[previousTrack].stop()
                previousTrack = NO_TRACK
            }
            updateTrackVolumes()
        }
    }

    private fun chooseTrack(playlist: IntArray, previous: Int): Int {
        val choices = playlist.filter { it != previous }
        return choices[Random.nextInt(choices.size)]
    }

    private fun switchTo(index: Int) {
        if (index == activeTrack) return

        if (previousTrack != NO_TRACK) {
            tracks[previousTrack].stop()
            previousTrack = NO_TRACK
        }
        previousTrack = activeTrack
        activeTrack = index

        tracks[index].apply {
            isLooping = true
            volume = 0f
            play()
        }
        fadeElapsed = 0f
        updateTrackVolumes()
    }

    private fun updateTrackVolumes() {
        val effectiveVolume = if (isMuted) 0f else volume
        val fade = (fadeElapsed / FADE_SECONDS).coerceIn(0f, 1f)
        if (activeTrack != NO_TRACK) tracks[activeTrack].volume = effectiveVolume * fade
        if (previousTrack != NO_TRACK) tracks[previousTrack].volume = effectiveVolume * (1f - fade)
    }

    override fun dispose() {
        menuButtonClick.dispose()
        gameButtonClick.dispose()
        navigationClick.dispose()
        tracks.forEach { track ->
            track.stop()
            track.dispose()
        }
    }

    private companion object {
        const val DEFAULT_VOLUME = 0.28f
        const val BUTTON_CLICK_VOLUME = 0.9f
        const val NAVIGATION_CLICK_VOLUME = 0.7f
        const val MENU_BUTTON_CLICK_PATH = "audio/button_click_menu.wav"
        const val GAME_BUTTON_CLICK_PATH = "audio/button_click_game.wav"
        const val NAVIGATION_CLICK_PATH = "audio/button_click_navigation.wav"
        const val FADE_SECONDS = 1.4f
        const val NO_TRACK = -1
        val MENU_TRACKS = intArrayOf(0, 1)
        val GAME_TRACKS = intArrayOf(2, 3, 4)
        val TRACK_PATHS = listOf(
            "audio/menu_forest_ambience.mp3",
            "audio/menu_sirens_in_darkness.mp3",
            "audio/game_rain_and_thunder.ogg",
            "audio/game_cathedral_forest.ogg",
            "audio/game_creepy_ambient.ogg"
        )
    }
}
