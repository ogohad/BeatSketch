package com.ohadgev.beatsketch.audio

import java.util.concurrent.ConcurrentHashMap

/**
 * Stores per-beat PCM chunks keyed by (trackId, beatIndex).
 * Lives outside SketchState so raw audio never enters Compose state.
 */
class AudioChunkRepository {

    private val chunks = ConcurrentHashMap<String, ShortArray>()

    fun store(trackId: String, beatIndex: Int, samples: ShortArray) {
        chunks[key(trackId, beatIndex)] = samples
    }

    fun get(trackId: String, beatIndex: Int): ShortArray? = chunks[key(trackId, beatIndex)]

    /** Highest beat index stored across all tracks, or -1 if empty. */
    fun maxBeatIndex(): Int =
        chunks.keys.mapNotNull { it.substringAfterLast(':').toIntOrNull() }.maxOrNull() ?: -1

    fun clear() = chunks.clear()

    private fun key(trackId: String, beatIndex: Int) = "$trackId:$beatIndex"
}