package com.chessme.core.designsystem.media

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class BoardSoundEvent {
    MOVE, CAPTURE, CHECK, CASTLE, GAME_OVER, ERROR
}

/**
 * 100% offline synthesized wooden board SFX + tactile haptics controller.
 * Generates crisp percussive wooden taps in memory with zero external audio asset dependencies.
 */
class BoardFeedbackController(private val context: Context) {

    private val audioExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "ChessMe-BoardAudio").apply { isDaemon = true }
    }
    @Volatile
    private var lastSoundAtMs: Long = 0L

    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    fun play(event: BoardSoundEvent, soundEnabled: Boolean, hapticsEnabled: Boolean) {
        if (hapticsEnabled) triggerHaptic(event)
        if (soundEnabled) playSynthesizedTone(event)
    }

    private fun triggerHaptic(event: BoardSoundEvent) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        val ms = when (event) {
            BoardSoundEvent.MOVE -> 12L
            BoardSoundEvent.CAPTURE -> 22L
            BoardSoundEvent.CHECK -> 35L
            BoardSoundEvent.CASTLE -> 18L
            BoardSoundEvent.GAME_OVER -> 45L
            BoardSoundEvent.ERROR -> 30L
        }
        runCatching {
            v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private fun playSynthesizedTone(event: BoardSoundEvent) {
        val now = System.currentTimeMillis()
        if (now - lastSoundAtMs < 40L) return
        lastSoundAtMs = now
        audioExecutor.execute {
            runCatching {
                val sampleRate = 22050
                val durationMs = when (event) {
                    BoardSoundEvent.MOVE -> 48
                    BoardSoundEvent.CAPTURE -> 72
                    BoardSoundEvent.CHECK -> 110
                    BoardSoundEvent.CASTLE -> 95
                    BoardSoundEvent.GAME_OVER -> 180
                    BoardSoundEvent.ERROR -> 85
                }
                val numSamples = (sampleRate * durationMs) / 1000
                val pcm = ShortArray(numSamples)
                val baseFreq = when (event) {
                    BoardSoundEvent.MOVE -> 230.0
                    BoardSoundEvent.CAPTURE -> 165.0
                    BoardSoundEvent.CHECK -> 520.0
                    BoardSoundEvent.CASTLE -> 260.0
                    BoardSoundEvent.GAME_OVER -> 392.0
                    BoardSoundEvent.ERROR -> 140.0
                }
                val decay = when (event) {
                    BoardSoundEvent.CHECK, BoardSoundEvent.GAME_OVER -> 16.0
                    else -> 42.0
                }
                for (i in 0 until numSamples) {
                    val t = i.toDouble() / sampleRate
                    val env = exp(-decay * t)
                    val wave = sin(2.0 * PI * baseFreq * t) * 0.7 + sin(2.0 * PI * (baseFreq * 2.1) * t) * 0.3
                    pcm[i] = (wave * env * 12000.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep(durationMs.toLong() + 30L)
                track.release()
            }
        }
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
