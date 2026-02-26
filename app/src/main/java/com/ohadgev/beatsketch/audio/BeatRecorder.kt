package com.ohadgev.beatsketch.audio

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper

/**
 * Captures microphone audio into per-beat PCM chunks.
 *
 * Beat boundaries are determined by sample counting on the audio thread —
 * not by the UI coroutine clock — so they are sample-accurate regardless of
 * scheduling jitter.
 *
 * A 5 ms half-cosine fade-in/fade-out is applied to every chunk to prevent
 * clicks at boundaries.
 */
class BeatRecorder(private val repository: AudioChunkRepository) {

    companion object {
        const val SAMPLE_RATE = 44100
        private const val CROSSFADE_MS = 5
    }

    @Volatile private var active = false
    private var audioRecord: AudioRecord? = null
    private var recordThread: Thread? = null

    /**
     * Opens AudioRecord and begins slicing samples into beat-sized chunks.
     *
     * @param trackId         Repository key for the track being recorded.
     * @param bpm             Current BPM; locked for the duration of this recording.
     * @param onBeatCommitted Called on the main thread each time a beat chunk is stored.
     */
    fun startRecording(
        trackId: String,
        bpm: Float,
        startBeatIndex: Int = 0,
        onBeatCommitted: (beatIndex: Int) -> Unit
    ) {
        val beatSamples = (SAMPLE_RATE * 60.0 / bpm).toInt()
        val crossfadeSamples = (SAMPLE_RATE * CROSSFADE_MS / 1000.0).toInt()

        val minBufBytes = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        // Internal AudioRecord buffer: at least one full beat so the ring never overflows
        val recBufBytes = maxOf(minBufBytes, beatSamples * 2)

        val rec = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            recBufBytes
        )
        audioRecord = rec
        rec.startRecording()
        active = true

        val mainHandler = Handler(Looper.getMainLooper())
        // Small read buffer — frequent reads keep latency low
        val readBuf = ShortArray(maxOf(minBufBytes / 2, 256))

        recordThread = Thread({
            var currentBeat = startBeatIndex
            val beatBuf = ShortArray(beatSamples)
            var beatFilled = 0

            while (active) {
                val read = rec.read(readBuf, 0, readBuf.size)
                if (read <= 0) continue

                var src = 0
                while (src < read) {
                    val toCopy = minOf(beatSamples - beatFilled, read - src)
                    System.arraycopy(readBuf, src, beatBuf, beatFilled, toCopy)
                    beatFilled += toCopy
                    src += toCopy

                    if (beatFilled >= beatSamples) {
                        val chunk = applyFades(beatBuf.copyOf(), crossfadeSamples)
                        repository.store(trackId, currentBeat, chunk)
                        val committed = currentBeat
                        mainHandler.post { onBeatCommitted(committed) }
                        currentBeat++
                        beatFilled = 0
                    }
                }
            }

            // Commit any remaining partial beat (zero-padded)
            if (beatFilled > 0) {
                val partial = ShortArray(beatSamples)
                System.arraycopy(beatBuf, 0, partial, 0, beatFilled)
                val chunk = applyFades(partial, crossfadeSamples)
                repository.store(trackId, currentBeat, chunk)
                val committed = currentBeat
                mainHandler.post { onBeatCommitted(committed) }
            }
        }, "BeatRecorder")

        recordThread!!.start()
    }

    fun stopRecording() {
        active = false
        audioRecord?.stop()        // unblocks any pending read()
        recordThread?.join(500)
        recordThread = null
        audioRecord?.release()
        audioRecord = null
    }

    private fun applyFades(samples: ShortArray, fadeSamples: Int): ShortArray {
        val fade = minOf(fadeSamples, samples.size / 4)
        for (i in 0 until fade) {
            val gain = i.toFloat() / fade
            samples[i] = (samples[i] * gain)
                .toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            val j = samples.size - 1 - i
            samples[j] = (samples[j] * gain)
                .toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return samples
    }
}