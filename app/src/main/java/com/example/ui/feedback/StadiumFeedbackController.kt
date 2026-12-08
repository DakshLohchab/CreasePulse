package com.example.ui.feedback

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import com.example.domain.CelebrationTier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

enum class StadiumSoundCue {
    FOUR,
    SIX,
    WICKET,
    MILESTONE
}

data class SensoryTriggerEvent(
    val eventId: Long,
    val soundCue: StadiumSoundCue?,
    val strongHaptic: Boolean,
    val confettiTier: CelebrationTier?
)

/**
 * Lightweight, zero-asset procedural stadium audio cue synthesizer.
 * Generates clean triad chimes via Android AudioTrack and skips gracefully on Robolectric / headless builds.
 */
object StadiumFeedbackController {

    private const val SAMPLE_RATE = 22050
    private val audioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun cueForTier(tier: CelebrationTier?): StadiumSoundCue? = when (tier) {
        CelebrationTier.FOUR -> StadiumSoundCue.FOUR
        CelebrationTier.SIX -> StadiumSoundCue.SIX
        CelebrationTier.WICKET -> StadiumSoundCue.WICKET
        CelebrationTier.BATTER_50,
        CelebrationTier.BATTER_100,
        CelebrationTier.BATTER_150,
        CelebrationTier.BOWLER_3W,
        CelebrationTier.BOWLER_5W,
        CelebrationTier.BOWLER_HAT_TRICK -> StadiumSoundCue.MILESTONE
        CelebrationTier.WIDE,
        CelebrationTier.NO_BALL,
        null -> null
    }

    fun playCue(cue: StadiumSoundCue) {
        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) return
        audioScope.launch {
            runCatching {
                val notesHz: List<Pair<Double, Int>> = when (cue) {
                    StadiumSoundCue.FOUR -> listOf(659.25 to 90, 880.0 to 130)
                    StadiumSoundCue.SIX -> listOf(523.25 to 85, 659.25 to 85, 783.99 to 95, 1046.5 to 170)
                    StadiumSoundCue.WICKET -> listOf(587.33 to 110, 440.0 to 120, 311.13 to 180)
                    StadiumSoundCue.MILESTONE -> listOf(523.25 to 90, 659.25 to 90, 783.99 to 110, 1046.5 to 210)
                }
                val pcm = buildSequencePcm(notesHz)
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
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                val totalMs = notesHz.sumOf { it.second.toLong() } + 80L
                Thread.sleep(totalMs)
                track.stop()
                track.release()
            }
        }
    }

    private fun buildSequencePcm(notesHz: List<Pair<Double, Int>>): ShortArray {
        val totalSamples = notesHz.sumOf { (_, ms) -> (SAMPLE_RATE * ms) / 1000 }
        val buffer = ShortArray(totalSamples)
        var offset = 0
        notesHz.forEach { (freq, durationMs) ->
            val count = (SAMPLE_RATE * durationMs) / 1000
            for (i in 0 until count) {
                val progress = i.toDouble() / count.toDouble()
                // Smooth attack and exponential decay envelope to prevent speaker clicks
                val env = (1.0 - progress) * if (i < 120) (i / 120.0) else 1.0
                val wave = sin(2.0 * PI * freq * i / SAMPLE_RATE) * 0.72 +
                    sin(4.0 * PI * freq * i / SAMPLE_RATE) * 0.18
                buffer[offset + i] = (wave * env * 14000.0).toInt().coerceIn(-32767, 32767).toShort()
            }
            offset += count
        }
        return buffer
    }
}
