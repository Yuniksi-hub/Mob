package com.mosman.zhuki

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

object BugSound {

    @Volatile private var playing = false
    private var thread: Thread? = null
    private var track: AudioTrack? = null

    fun startScream(context: Context) {
        stop()

        val sr = 22050
        val minBuf = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)

        try {
            val t = AudioTrack(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
                AudioFormat.Builder()
                    .setSampleRate(sr)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
                maxOf(minBuf, sr / 4),
                AudioTrack.MODE_STREAM,
                AudioManager.AUDIO_SESSION_ID_GENERATE
            )

            track = t
            playing = true

            thread = Thread {
                val buf = ShortArray(1024)
                var phase = 0.0
                var freq = 90.0

                while (playing && !Thread.currentThread().isInterrupted) {
                    for (i in buf.indices) {
                        if (!playing) break

                        freq += Random.nextDouble(-2.0, 2.0)
                        freq = freq.coerceIn(70.0, 160.0)
                        phase += 2 * PI * freq / sr

                        val v = sin(phase) * 0.6 + sin(phase * 2) * 0.25 + sin(phase * 3.7) * 0.15
                        buf[i] = (v * Short.MAX_VALUE * 0.35).toInt().toShort()
                    }

                    if (playing) {
                        try {
                            t.write(buf, 0, buf.size)
                        } catch (_: Exception) {
                            break
                        }
                    }
                }

                try {
                    t.flush()
                    t.stop()
                    t.release()
                } catch (_: Exception) {}
            }.apply {
                isDaemon = true
                name = "bug-scream"
                start()
            }

            t.play()

        } catch (e: Exception) {
            e.printStackTrace()
            playing = false
            track = null
            thread = null
        }
    }

    fun stop() {
        playing = false

        thread?.let { th ->
            try {
                th.join(500)
            } catch (_: InterruptedException) {}
        }
        thread = null

        track?.let { t ->
            try {
                if (t.playState == AudioTrack.PLAYSTATE_PLAYING) t.stop()
                t.release()
            } catch (_: Exception) {}
        }
        track = null
    }
}