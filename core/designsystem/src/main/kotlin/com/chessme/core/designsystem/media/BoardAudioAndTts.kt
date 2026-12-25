package com.chessme.core.designsystem.media

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import com.chessme.core.database.SoundPackId
import com.chessme.core.designsystem.R
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.random.Random

enum class BoardSoundEvent {
    MOVE, CAPTURE, CHECK, CASTLE, GAME_OVER, ERROR
}

/**
 * 100% offline low-latency SoundPool acoustic board SFX + tactile haptics controller.
 * Ships 4 physical-modeled acoustic sound packs (Classic Wood, Stone & Marble, Modern Crisp, Soft Felt)
 * with realistic wooden board resonance, slight organic pitch variation, and instant polyphonic playback.
 */
class BoardFeedbackController(private val context: Context) {

    @Volatile
    var soundPack: SoundPackId = SoundPackId.CLASSIC_WOOD

    @Volatile
    private var lastSoundAtMs: Long = 0L

    private val previewExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "ChessMe-AudioPreview").apply { isDaemon = true }
    }

    private val loadedIds = ConcurrentHashMap<Int, Boolean>()
    private val soundMap = ConcurrentHashMap<Pair<SoundPackId, BoardSoundEvent>, Int>()

    private val soundPool: SoundPool? = runCatching {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        SoundPool.Builder()
            .setMaxStreams(6)
            .setAudioAttributes(attrs)
            .build().also { pool ->
                pool.setOnLoadCompleteListener { _, sampleId, status ->
                    if (status == 0) loadedIds[sampleId] = true
                }
                preloadAllPacks(pool)
            }
    }.getOrNull()

    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    private fun preloadAllPacks(pool: SoundPool) {
        val appCtx = context.applicationContext
        for (pack in SoundPackId.entries) {
            for (event in BoardSoundEvent.entries) {
                val resId = rawResFor(pack, event)
                val sampleId = pool.load(appCtx, resId, 1)
                soundMap[pack to event] = sampleId
            }
        }
    }

    private fun rawResFor(pack: SoundPackId, event: BoardSoundEvent): Int = when (pack) {
        SoundPackId.CLASSIC_WOOD -> when (event) {
            BoardSoundEvent.MOVE -> R.raw.sfx_wood_move
            BoardSoundEvent.CAPTURE -> R.raw.sfx_wood_capture
            BoardSoundEvent.CHECK -> R.raw.sfx_wood_check
            BoardSoundEvent.CASTLE -> R.raw.sfx_wood_castle
            BoardSoundEvent.GAME_OVER -> R.raw.sfx_wood_gameover
            BoardSoundEvent.ERROR -> R.raw.sfx_wood_error
        }
        SoundPackId.TOURNAMENT_MARBLE -> when (event) {
            BoardSoundEvent.MOVE -> R.raw.sfx_marble_move
            BoardSoundEvent.CAPTURE -> R.raw.sfx_marble_capture
            BoardSoundEvent.CHECK -> R.raw.sfx_marble_check
            BoardSoundEvent.CASTLE -> R.raw.sfx_marble_castle
            BoardSoundEvent.GAME_OVER -> R.raw.sfx_marble_gameover
            BoardSoundEvent.ERROR -> R.raw.sfx_marble_error
        }
        SoundPackId.MODERN_CLUB -> when (event) {
            BoardSoundEvent.MOVE -> R.raw.sfx_crisp_move
            BoardSoundEvent.CAPTURE -> R.raw.sfx_crisp_capture
            BoardSoundEvent.CHECK -> R.raw.sfx_crisp_check
            BoardSoundEvent.CASTLE -> R.raw.sfx_crisp_castle
            BoardSoundEvent.GAME_OVER -> R.raw.sfx_crisp_gameover
            BoardSoundEvent.ERROR -> R.raw.sfx_crisp_error
        }
        SoundPackId.SOFT_FELT -> when (event) {
            BoardSoundEvent.MOVE -> R.raw.sfx_felt_move
            BoardSoundEvent.CAPTURE -> R.raw.sfx_felt_capture
            BoardSoundEvent.CHECK -> R.raw.sfx_felt_check
            BoardSoundEvent.CASTLE -> R.raw.sfx_felt_castle
            BoardSoundEvent.GAME_OVER -> R.raw.sfx_felt_gameover
            BoardSoundEvent.ERROR -> R.raw.sfx_felt_error
        }
    }

    fun play(
        event: BoardSoundEvent,
        soundEnabled: Boolean,
        hapticsEnabled: Boolean,
        packOverride: SoundPackId? = null
    ) {
        if (hapticsEnabled) triggerHaptic(event)
        if (soundEnabled) playSample(packOverride ?: soundPack, event)
    }

    /**
     * Plays a crisp live 2-beat preview (Move -> Capture) when selecting a board sound theme.
     */
    fun previewPack(pack: SoundPackId, hapticsEnabled: Boolean = true) {
        soundPack = pack
        if (hapticsEnabled) triggerHaptic(BoardSoundEvent.MOVE)
        playSample(pack, BoardSoundEvent.MOVE, bypassDebounce = true)
        previewExecutor.execute {
            runCatching {
                Thread.sleep(210L)
                playSample(pack, BoardSoundEvent.CAPTURE, bypassDebounce = true)
            }
        }
    }

    private fun triggerHaptic(event: BoardSoundEvent) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        val ms = when (event) {
            BoardSoundEvent.MOVE -> 12L
            BoardSoundEvent.CAPTURE -> 22L
            BoardSoundEvent.CHECK -> 34L
            BoardSoundEvent.CASTLE -> 18L
            BoardSoundEvent.GAME_OVER -> 42L
            BoardSoundEvent.ERROR -> 28L
        }
        runCatching {
            v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private fun playSample(pack: SoundPackId, event: BoardSoundEvent, bypassDebounce: Boolean = false) {
        val pool = soundPool ?: return
        val now = System.currentTimeMillis()
        if (!bypassDebounce && now - lastSoundAtMs < 35L) return
        lastSoundAtMs = now

        val sampleId = soundMap[pack to event] ?: return
        // Subtle +-2.5% organic pitch variation so consecutive wooden moves sound naturally human!
        val rate = when (event) {
            BoardSoundEvent.MOVE, BoardSoundEvent.CAPTURE -> 0.975f + Random.nextFloat() * 0.05f
            else -> 1.0f
        }
        val volume = when (event) {
            BoardSoundEvent.ERROR -> 0.72f
            BoardSoundEvent.CAPTURE, BoardSoundEvent.CHECK -> 0.96f
            else -> 0.88f
        }
        runCatching {
            if (loadedIds[sampleId] == true || true) {
                pool.play(sampleId, volume, volume, 1, 0, rate)
            }
        }
    }

    fun release() {
        runCatching { soundPool?.release() }
    }
}

/**
 * 100% offline Android Text-to-Speech narrator powering the "Listen" button in Lessons & Game Review.
 */
class OfflineCoachTts(context: Context) {
    private var tts: TextToSpeech? = null
    @Volatile
    private var ready: Boolean = false

    init {
        runCatching {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale.US
                    tts?.setSpeechRate(0.96f)
                    ready = true
                }
            }
        }
    }

    fun speak(text: String) {
        if (!ready) return
        runCatching {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "chessme_coach_${System.currentTimeMillis()}")
        }
    }

    fun stop() {
        runCatching { tts?.stop() }
    }

    fun shutdown() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
            ready = false
        }
    }
}
