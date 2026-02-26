package com.ohadgev.beatsketch.audio

import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Plays a click track at the given BPM using a streaming AudioTrack.
 *
 * Each beat buffer is exactly one beat long (same trick as BeatPlayer) so
 * write() blocks for ~1 beat, keeping the click naturally in sync with
 * the audio hardware clock rather than relying on sleep/delay.
 *
 * Downbeat clicks are higher-pitched and louder than off-beat clicks.
 */
class Metronome {

    companion object {
        private const val SAMPLE_RATE    = BeatRecorder.SAMPLE_RATE
        private const val CLICK_MS       = 18       // short snap
        private const val DOWNBEAT_FREQ  = 1800.0   // Hz — high woodblock (beat 1)
        private const val OFFBEAT_FREQ   = 900.0    // Hz — low woodblock
        private const val DOWNBEAT_AMP   = 0.92f
        private const val OFFBEAT_AMP    = 0.60f
        private const val DECAY          = 220.0    // sharper decay = snappier click
    }

    @Volatile private var active = false
    private var audioTrack: AudioTrack? = null
    private var thread: Thread? = null

    fun start(bpm: Float, beatsPerMeasure: Int, startBeatIndex: Int = 0) {
        stop()
        active = true

        val beatSamples   = (SAMPLE_RATE * 60.0 / bpm).toInt()
        val downbeatClick = generateClick(DOWNBEAT_FREQ, DOWNBEAT_AMP)
        val offbeatClick  = generateClick(OFFBEAT_FREQ,  OFFBEAT_AMP)

        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val track = AudioTrack.Builder()
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(beatSamples * 2, minBuf))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        audioTrack = track
        track.play()

        thread = Thread({
            var beatIndex = startBeatIndex
            while (active) {
                val click   = if (beatIndex % beatsPerMeasure == 0) downbeatClick else offbeatClick
                val beatBuf = ShortArray(beatSamples)
                System.arraycopy(click, 0, beatBuf, 0, minOf(click.size, beatSamples))
                track.write(beatBuf, 0, beatBuf.size)
                beatIndex++
            }
        }, "Metronome")
        thread!!.start()
    }

    fun stop() {
        active = false
        try {
            audioTrack?.pause()
            audioTrack?.flush()
        } catch (_: Exception) {}
        thread?.join(500)
        thread = null
        try {
            audioTrack?.stop()
            audioTrack?.release()
        } catch (_: Exception) {}
        audioTrack = null
    }

    private fun generateClick(freqHz: Double, amplitude: Float): ShortArray {
        val samples = SAMPLE_RATE * CLICK_MS / 1000
        return ShortArray(samples) { i ->
            val t     = i.toDouble() / SAMPLE_RATE
            val decay = exp(-t * DECAY)
            val v     = amplitude * decay * sin(2.0 * PI * freqHz * t)
            (v * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
    }
}
