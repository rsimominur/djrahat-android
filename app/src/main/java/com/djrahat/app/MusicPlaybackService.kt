package com.djrahat.app

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

class DeviceAudioEffects(sessionId: Int) {
    private val equalizer = runCatching { Equalizer(0, sessionId).apply { enabled = true } }.getOrNull()
    private val bassBoost = runCatching { BassBoost(0, sessionId) }.getOrNull()
    private val virtualizer = runCatching { Virtualizer(0, sessionId) }.getOrNull()
    private val reverb = runCatching {
        PresetReverb(0, sessionId).apply { preset = PresetReverb.PRESET_LARGEHALL }
    }.getOrNull()

    val available: Boolean
        get() = equalizer != null || bassBoost != null || virtualizer != null || reverb != null

    val bandCount: Int
        get() = runCatching { equalizer?.numberOfBands?.toInt() ?: 0 }.getOrDefault(0)

    val minBandDb: Int
        get() = runCatching { (equalizer?.bandLevelRange?.get(0)?.toInt() ?: -1500) / 100 }.getOrDefault(-15)

    val maxBandDb: Int
        get() = runCatching { (equalizer?.bandLevelRange?.get(1)?.toInt() ?: 1500) / 100 }.getOrDefault(15)

    val bassPercent: Int
        get() = runCatching { (bassBoost?.roundedStrength?.toInt() ?: 0) / 10 }.getOrDefault(0)

    val virtualizerPercent: Int
        get() = runCatching { (virtualizer?.roundedStrength?.toInt() ?: 0) / 10 }.getOrDefault(0)

    val reverbEnabled: Boolean
        get() = runCatching { reverb?.enabled ?: false }.getOrDefault(false)

    fun bandLabel(index: Int): String = runCatching {
        val hz = (equalizer?.getCenterFreq(index.toShort()) ?: 0) / 1000
        if (hz >= 1000) String.format("%.1f kHz", hz / 1000f) else "$hz Hz"
    }.getOrDefault("Band " + (index + 1))

    fun getBandLevelDb(index: Int): Int =
        runCatching { (equalizer?.getBandLevel(index.toShort())?.toInt() ?: 0) / 100 }.getOrDefault(0)

    fun setBandLevelDb(index: Int, db: Int) {
        runCatching {
            val level = (db.coerceIn(minBandDb, maxBandDb) * 100).toShort()
            equalizer?.setBandLevel(index.toShort(), level)
        }
    }

    fun setBassPercent(percent: Int) {
        runCatching {
            val strength = (percent.coerceIn(0, 100) * 10).toShort()
            bassBoost?.setStrength(strength)
            bassBoost?.enabled = percent > 0
        }
    }

    fun setVirtualizerPercent(percent: Int) {
        runCatching {
            val strength = (percent.coerceIn(0, 100) * 10).toShort()
            virtualizer?.setStrength(strength)
            virtualizer?.enabled = percent > 0
        }
    }

    fun setReverb(enabled: Boolean) {
        runCatching { reverb?.enabled = enabled }
    }

    fun applyPreset(name: String) {
        val curve = when (name.lowercase()) {
            "bass" -> listOf(-3, 0, 4, 6, 6)
            "pop" -> listOf(-1, 2, 4, 2, -1)
            "rock" -> listOf(4, 2, -1, 3, 5)
            "jazz" -> listOf(3, 1, -2, 2, 4)
            "dance" -> listOf(5, 3, 0, 3, 5)
            else -> listOf(0, 0, 0, 0, 0)
        }
        for (band in 0 until bandCount) {
            val sourceIndex = if (bandCount <= 1) 2 else band * 4 / (bandCount - 1)
            setBandLevelDb(band, curve[sourceIndex])
        }
        when (name.lowercase()) {
            "bass" -> { setBassPercent(70); setVirtualizerPercent(25); setReverb(false) }
            "dance" -> { setBassPercent(55); setVirtualizerPercent(35); setReverb(false) }
            "jazz" -> { setBassPercent(15); setVirtualizerPercent(20); setReverb(true) }
            "pop" -> { setBassPercent(20); setVirtualizerPercent(15); setReverb(false) }
            "rock" -> { setBassPercent(30); setVirtualizerPercent(15); setReverb(false) }
            else -> reset()
        }
    }

    fun reset() {
        for (band in 0 until bandCount) setBandLevelDb(band, 0)
        setBassPercent(0)
        setVirtualizerPercent(0)
        setReverb(false)
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { reverb?.release() }
    }
}

object AudioEffectsController {
    @Volatile
    var current: DeviceAudioEffects? = null
        private set

    @Synchronized
    fun attach(sessionId: Int) {
        if (sessionId <= 0) return
        current?.let { existing ->
            current = null
            existing.release()
        }
        current = runCatching { DeviceAudioEffects(sessionId).takeIf { it.available } }.getOrNull()
    }

    @Synchronized
    fun release() {
        current?.release()
        current = null
    }
}

@OptIn(UnstableApi::class)
class MusicPlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this).build()
        exoPlayer = player
        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                AudioEffectsController.attach(audioSessionId)
            }
        })
        if (player.audioSessionId > 0) AudioEffectsController.attach(player.audioSessionId)
        mediaSession = MediaSession.Builder(this, player).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        AudioEffectsController.release()
        mediaSession?.release()
        mediaSession = null
        exoPlayer?.release()
        exoPlayer = null
        super.onDestroy()
    }
}
