package com.ohadgev.beatsketch.audio

import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper

/**
 * Plays back per-beat PCM chunks from the repository, mixing all tracks together.
 *
 * The AudioTrack internal buffer is sized to exactly one beat so each write()
 * call blocks for approximately one beat's duration. The visual beat index is
 * advanced on the main thread right after each write returns — i.e., right as
 * that beat starts playing — giving accurate visual/audio sync.
 */
class BeatPlayer(private val repository: AudioChunkRepository) {

    @Volatile private var active = false
    private var audioTrack: AudioTrack? = null
    private var playThread: Thread? = null

    /**
     * Starts looped beat playback.
     *
     * @param trackIds       All track IDs to mix together.
     * @param bpm            BPM at the moment playback starts; locked for the session.
     * @param onBeatAdvanced Called on the main thread each time a new beat begins playing.
     */
    fun startPlayback(
        trackIds: List<String>,
        bpm: Float,
        onBeatAdvanced: (beatIndex: Int) -> Unit
    ) {
        val totalBeats = repository.maxBeatIndex() + 1
        if (totalBeats <= 0) return

        val beatSamples = (BeatRecorder.SAMPLE_RATE * 60.0 / bpm).toInt()
        // One-beat buffer: write() blocks ~1 beat, giving natural audio-visual sync
        val bufSizeBytes = beatSamples * 2  // shorts → bytes
        val minBufBytes = AudioTrack.getMinBufferSize(
            BeatRecorder.SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )

        val track = AudioTrack.Builder()
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(BeatRecorder.SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(bufSizeBytes, minBufBytes))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        audioTrack = track
        track.play()
        active = true

        val mainHandler = Handler(Looper.getMainLooper())

        playThread = Thread({
            var beatIndex = 0
            while (active) {
                val mixed = mix(beatIndex, trackIds, beatSamples, totalBeats)
                track.write(mixed, 0, mixed.size)   // blocks ~1 beat once buffer is full
                if (!active) break
                mainHandler.post { onBeatAdvanced(beatIndex) }
                beatIndex = (beatIndex + 1) % totalBeats
            }
        }, "BeatPlayer")

        playThread!!.start()
    }

    fun stopPlayback() {
        active = false
        try {
            audioTrack?.pause()
            audioTrack?.flush()  // discards queued audio, unblocks blocking write()
        } catch (_: Exception) {}
        playThread?.join(2000)
        playThread = null
        try {
            audioTrack?.stop()
            audioTrack?.release()
        } catch (_: Exception) {}
        audioTrack = null
    }

    private fun mix(
        beatIndex: Int,
        trackIds: List<String>,
        beatSamples: Int,
        totalBeats: Int
    ): ShortArray {
        val out = ShortArray(beatSamples)
        if (beatIndex >= totalBeats) return out
        for (trackId in trackIds) {
            val chunk = repository.get(trackId, beatIndex) ?: continue
            val len = minOf(chunk.size, beatSamples)
            for (i in 0 until len) {
                val sum = out[i].toInt() + chunk[i].toInt()
                out[i] = sum.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }
        return out
    }
}