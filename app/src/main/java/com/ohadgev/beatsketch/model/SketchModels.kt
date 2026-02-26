package com.ohadgev.beatsketch.model

enum class RecordingState { IDLE, COUNT_IN, RECORDING }

enum class BeatState { EMPTY, RECORDED, ACTIVE }

data class Beat(
    val index: Int,
    val trackId: String,
    val state: BeatState = BeatState.EMPTY
)

data class Track(
    val id: String,
    val name: String,
    val beats: List<Beat>
)

data class SketchState(
    val tracks: List<Track>,
    val currentBeatIndex: Int,
    val isPlaying: Boolean,
    val bpm: Float = 120f,
    val recordingState: RecordingState = RecordingState.IDLE,
    val countInRemaining: Int = 0,
    val activeTrackId: String? = null,
    val totalBeats: Int = 16,
    val beatsPerMeasure: Int = 4
)
