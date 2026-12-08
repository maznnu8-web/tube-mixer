package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

class SoundAndHapticManager(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    var soundEnabled: Boolean = true

    @Volatile
    var musicEnabled: Boolean = true
        set(value) {
            field = value
            if (!value) stopMusic() else if (isForeground) startMusic()
        }

    @Volatile
    var vibrateEnabled: Boolean = true

    @Volatile
    private var isForeground: Boolean = true

    private var musicJob: Job? = null

    fun onForegroundChanged(foreground: Boolean) {
        isForeground = foreground
        if (foreground && musicEnabled) {
            startMusic()
        } else {
            stopMusic()
        }
    }

    fun playSelect() {
        if (!soundEnabled) return
        playToneSequence(
            listOf(
                ToneSegment(freqStart = 420.0, freqEnd = 620.0, durationMs = 85, volume = 0.22f, wave = WaveType.SINE)
            )
        )
    }

    fun playPour() {
        if (!soundEnabled) return
        playToneSequence(
            listOf(
                ToneSegment(freqStart = 320.0, freqEnd = 210.0, durationMs = 150, volume = 0.25f, wave = WaveType.TRIANGLE),
                ToneSegment(freqStart = 480.0, freqEnd = 560.0, durationMs = 70, volume = 0.14f, wave = WaveType.SINE),
            )
        )
    }

    fun playError() {
        if (!soundEnabled) return
        playToneSequence(
            listOf(
                ToneSegment(freqStart = 160.0, freqEnd = 110.0, durationMs = 170, volume = 0.28f, wave = WaveType.SAWTOOTH)
            )
        )
    }

    fun playWin() {
        if (!soundEnabled) return
        playToneSequence(
            listOf(
                ToneSegment(523.25, 523.25, 110, 0.24f, WaveType.SINE),
                ToneSegment(659.25, 659.25, 110, 0.24f, WaveType.SINE),
                ToneSegment(783.99, 783.99, 110, 0.24f, WaveType.SINE),
                ToneSegment(1046.50, 1046.50, 260, 0.28f, WaveType.SINE),
            )
        )
    }

    fun vibrateLight() {
        vibrate(20L)
    }

    fun vibrateError() {
        vibrate(55L)
    }

    fun vibrateSuccess() {
        if (!vibrateEnabled) return
        val vibrator = getVibrator() ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(
                VibrationEffect.createWaveform(longArrayOf(0, 45, 50, 75), -1)
            )
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(80L)
        }
    }

    private fun vibrate(durationMs: Long) {
        if (!vibrateEnabled) return
        val vibrator = getVibrator() ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(durationMs)
        }
    }

    private fun getVibrator(): Vibrator? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun startMusic() {
        if (musicJob?.isActive == true) return
        musicJob = scope.launch {
            val sampleRate = 22050
            val bufferSamples = sampleRate * 2 // 2-second seamless chord loop
            val pcm = ShortArray(bufferSamples)
            // Soft ambient Cmaj7 pad (C4=261.63, E4=329.63, G4=392.00) with gentle breathing envelope
            val freqs = doubleArrayOf(130.81, 196.00, 261.63, 329.63)
            for (i in 0 until bufferSamples) {
                val t = i.toDouble() / sampleRate
                val env = 0.5 - 0.5 * kotlin.math.cos(2.0 * PI * t / 2.0)
                var sample = 0.0
                for (f in freqs) {
                    sample += sin(2.0 * PI * f * t)
                }
                val scaled = (sample / freqs.size) * 0.035 * (0.65 + 0.35 * env)
                pcm[i] = (scaled * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }

            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(maxOf(minBuf, pcm.size * 2))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Exception) {
                return@launch
            }

            try {
                track.play()
                while (isActive && musicEnabled && isForeground) {
                    track.write(pcm, 0, pcm.size)
                }
            } catch (_: Exception) {
            } finally {
                try {
                    track.stop()
                    track.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun stopMusic() {
        musicJob?.cancel()
        musicJob = null
    }

    private fun playToneSequence(segments: List<ToneSegment>) {
        scope.launch {
            val sampleRate = 22050
            val totalSamples = segments.sumOf { (sampleRate * it.durationMs) / 1000 }
            if (totalSamples <= 0) return@launch
            val pcm = ShortArray(totalSamples)

            var offset = 0
            for (seg in segments) {
                val count = (sampleRate * seg.durationMs) / 1000
                var phase = 0.0
                for (i in 0 until count) {
                    val progress = i.toDouble() / count.coerceAtLeast(1)
                    val freq = seg.freqStart + (seg.freqEnd - seg.freqStart) * progress
                    phase += 2.0 * PI * freq / sampleRate
                    val raw = when (seg.wave) {
                        WaveType.SINE -> sin(phase)
                        WaveType.TRIANGLE -> {
                            val norm = (phase / (2.0 * PI)) % 1.0
                            4.0 * kotlin.math.abs(norm - 0.5) - 1.0
                        }
                        WaveType.SAWTOOTH -> {
                            val norm = (phase / (2.0 * PI)) % 1.0
                            2.0 * norm - 1.0
                        }
                    }
                    // Smooth fade-in and fade-out to avoid clicks
                    val attack = (i / (sampleRate * 0.008)).coerceAtMost(1.0)
                    val release = ((count - i) / (sampleRate * 0.02)).coerceAtMost(1.0)
                    val sample = raw * seg.volume * minOf(attack, release)
                    pcm[offset + i] = (sample * Short.MAX_VALUE)
                        .toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        .toShort()
                }
                offset += count
            }

            try {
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
                val sleepMs = segments.sumOf { it.durationMs.toLong() } + 40L
                kotlinx.coroutines.delay(sleepMs)
                track.stop()
                track.release()
            } catch (_: Exception) {
            }
        }
    }

    fun release() {
        stopMusic()
        scope.cancel()
    }

    private enum class WaveType { SINE, TRIANGLE, SAWTOOTH }

    private data class ToneSegment(
        val freqStart: Double,
        val freqEnd: Double,
        val durationMs: Int,
        val volume: Float,
        val wave: WaveType,
    )
}
