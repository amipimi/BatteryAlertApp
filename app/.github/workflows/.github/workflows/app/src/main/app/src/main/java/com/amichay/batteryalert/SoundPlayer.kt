package com.amichay.batteryalert

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.sin

object SoundPlayer {

    val soundNames = listOf(
        "צליל וי / הצלחה (ברירת מחדל)",
        "תרועת ניצחון קצרה",
        "פעמון עדין",
        "צפצוף כפול חד"
    )

    fun playSound(index: Int) {
        thread {
            when (index) {
                0 -> playSequence(listOf(523.25 to 120, 659.25 to 120, 783.99 to 250)) // C5-E5-G5
                1 -> playSequence(listOf(523.25 to 100, 659.25 to 100, 783.99 to 100, 1046.50 to 350)) // Fanfare
                2 -> playSequence(listOf(880.0 to 180, 1174.66 to 300)) // Chime
                3 -> playSequence(listOf(1000.0 to 120, 0.0 to 80, 1000.0 to 180)) // Double beep
                else -> playSequence(listOf(523.25 to 120, 659.25 to 120, 783.99 to 250))
            }
        }
    }

    private fun playSequence(notes: List<Pair<Double, Int>>) {
        val sampleRate = 44100
        for ((freq, durationMs) in notes) {
            val numSamples = (durationMs * sampleRate) / 1000
            val buffer = ShortArray(numSamples)
            for (i in 0 until numSamples) {
                if (freq > 0) {
                    val angle = 2.0 * PI * i * freq / sampleRate
                    // Apply smooth fade-out at the end of each note to prevent clicks
                    val envelope = if (i > numSamples - 400) (numSamples - i) / 400.0 else 1.0
                    buffer[i] = (sin(angle) * Short.MAX_VALUE * 0.7 * envelope).toInt().toShort()
                } else {
                    buffer[i] = 0
                }
            }

            val audioTrack = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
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
                .setBufferSizeInBytes(buffer.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            audioTrack.write(buffer, 0, buffer.size)
            audioTrack.play()
            Thread.sleep(durationMs.toLong())
            audioTrack.release()
        }
    }
}
