package app.ringfile

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

val Sounds = listOf("Silence", "Rain", "Drone", "432 Hz", "528 Hz", "Binaural")
private const val RATE = 44100

/** Makes the sit sounds on the phone, so no audio files. "Bell" rings once and ends itself. */
class Sound(private val kind: String) {
    @Volatile private var playing = true

    fun stop() { playing = false }

    fun start() = thread {
        val format = AudioFormat.Builder().setSampleRate(RATE)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build()
        val size = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
        val track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
            .setAudioFormat(format).setBufferSizeInBytes(size * 2).build()
        val buffer = ShortArray(4096)
        var n = 0L
        var low = 0f
        fun wave(hz: Double) = sin(2 * PI * hz * n / RATE).toFloat()
        track.play()
        while (playing && !(kind == "Bell" && n > RATE * 3)) {
            for (i in buffer.indices step 2) {
                var left: Float
                var right: Float
                when (kind) {
                    "Rain" -> {
                        low += 0.12f * (Random.nextFloat() * 2 - 1 - low)
                        left = low * 0.5f + (Random.nextFloat() - 0.5f) * 0.03f
                        right = left
                    }
                    "Drone" -> {
                        left = (wave(110.0) * 0.10f + wave(165.0) * 0.06f + wave(220.3) * 0.04f) * (0.85f + 0.15f * wave(0.08))
                        right = left
                    }
                    "432 Hz" -> { left = wave(432.0) * 0.09f; right = left }
                    "528 Hz" -> { left = wave(528.0) * 0.09f; right = left }
                    "Binaural" -> { left = wave(200.0) * 0.12f; right = wave(210.0) * 0.12f }
                    else -> { left = wave(528.0) * 0.25f * exp(-2.0 * n / RATE).toFloat(); right = left }
                }
                val fade = (n / (RATE * 0.5f)).coerceAtMost(1f) * 32767f
                buffer[i] = (left * fade).toInt().toShort()
                buffer[i + 1] = (right * fade).toInt().toShort()
                n++
            }
            track.write(buffer, 0, buffer.size)
        }
        track.stop()
        track.release()
    }
}
