package com.jarvis.assistant.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Generates a crisp, futuristic soft cyber-click sound in memory for every button/card tap.
 * Requires zero external audio assets and never blocks the UI thread.
 */
object UiSoundPlayer {

    private const val SAMPLE_RATE = 22_050
    private val executor = Executors.newSingleThreadExecutor()

    private val clickPcm: ShortArray by lazy {
        val durationSec = 0.045
        val count = (SAMPLE_RATE * durationSec).toInt()
        ShortArray(count) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * 95.0)
            val f1 = sin(2.0 * PI * 1450.0 * t)
            val f2 = sin(2.0 * PI * 680.0 * t) * 0.45
            ((f1 + f2) * env * 12000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    fun playClick() {
        executor.execute {
            var track: AudioTrack? = null
            try {
                val pcm = clickPcm
                val byteSize = pcm.size * 2
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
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
                    .setBufferSizeInBytes(byteSize)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep(60L)
            } catch (_: Throwable) {
            } finally {
                runCatching { track?.stop() }
                runCatching { track?.release() }
            }
        }
    }
}
