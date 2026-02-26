package com.ohadgev.beatsketch

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ohadgev.beatsketch.ai.ClaudeProxyClient
import com.ohadgev.beatsketch.audio.AudioChunkRepository
import com.ohadgev.beatsketch.audio.BeatPlayer
import com.ohadgev.beatsketch.audio.BeatRecorder
import com.ohadgev.beatsketch.audio.Metronome
import com.ohadgev.beatsketch.model.Beat
import com.ohadgev.beatsketch.model.BeatState
import com.ohadgev.beatsketch.model.RecordingState
import com.ohadgev.beatsketch.model.SketchState
import com.ohadgev.beatsketch.model.Track
import java.util.UUID
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class SketchViewModel : ViewModel() {

    var sketchState by mutableStateOf(createInitialState())
        private set
    var isClaudeLoading by mutableStateOf(false)
        private set
    var claudeReply by mutableStateOf<String?>(null)
        private set
    var claudeError by mutableStateOf<String?>(null)
        private set

    private val audioRepository = AudioChunkRepository()
    private val beatRecorder    = BeatRecorder(audioRepository)
    private val beatPlayer      = BeatPlayer(audioRepository)
    private val metronome       = Metronome()

    var isMetronomeEnabled by mutableStateOf(true)
        private set

    fun toggleMetronome() {
        isMetronomeEnabled = !isMetronomeEnabled
        if (!isMetronomeEnabled) metronome.stop()
    }

    private var lastTapTimestampMillis: Long? = null
    private var beatClockJob: Job? = null
    private var countInJob: Job? = null
    private val claudeProxyClient = ClaudeProxyClient()

    val tempoLabel: String get() = "${sketchState.bpm.roundToInt()} BPM"

    companion object {
        private const val COUNT_IN_BEATS         = 4   // always one 4/4 measure
        private val TOTAL_BEATS_OPTIONS          = listOf(4, 8, 16, 32)
        private val BEATS_PER_MEASURE_OPTIONS    = listOf(2, 3, 4, 5, 6)
        private const val MAX_TRACKS             = 4
    }

    // ── Grid config ───────────────────────────────────────────────────────────

    fun cycleTotalBeats() {
        if (sketchState.recordingState != RecordingState.IDLE) return
        val idx  = TOTAL_BEATS_OPTIONS.indexOf(sketchState.totalBeats)
        val next = TOTAL_BEATS_OPTIONS[(idx + 1) % TOTAL_BEATS_OPTIONS.size]
        audioRepository.clear()
        sketchState = sketchState.copy(
            totalBeats = next,
            tracks = sketchState.tracks.map { t ->
                t.copy(beats = List(next) { bi -> Beat(bi, t.id) })
            },
            currentBeatIndex = 0
        )
    }

    fun cycleBeatsPerMeasure() {
        if (sketchState.recordingState != RecordingState.IDLE) return
        val idx  = BEATS_PER_MEASURE_OPTIONS.indexOf(sketchState.beatsPerMeasure)
        val next = BEATS_PER_MEASURE_OPTIONS[(idx + 1) % BEATS_PER_MEASURE_OPTIONS.size]
        sketchState = sketchState.copy(beatsPerMeasure = next)
    }

    fun addTrack() {
        if (sketchState.tracks.size >= MAX_TRACKS) return
        if (sketchState.recordingState != RecordingState.IDLE) return
        val id = UUID.randomUUID().toString()
        val newTrack = Track(
            id    = id,
            name  = "Track ${sketchState.tracks.size + 1}",
            beats = List(sketchState.totalBeats) { bi -> Beat(bi, id) }
        )
        sketchState = sketchState.copy(tracks = sketchState.tracks + newTrack)
    }

    // ── Playback ──────────────────────────────────────────────────────────────

    fun setPlaying(isPlaying: Boolean) {
        sketchState = sketchState.copy(isPlaying = isPlaying)
        if (isPlaying) {
            stopBeatClock()
            val trackIds = sketchState.tracks.map { it.id }
            beatPlayer.startPlayback(trackIds, sketchState.bpm) { beatIndex ->
                sketchState = sketchState.copy(currentBeatIndex = beatIndex)
            }
            if (isMetronomeEnabled) metronome.start(sketchState.bpm, sketchState.beatsPerMeasure)
        } else {
            beatPlayer.stopPlayback()
            metronome.stop()
        }
    }

    // ── Beat clock (visual only — used during recording) ──────────────────────

    private fun startBeatClock() {
        beatClockJob?.cancel()
        beatClockJob = viewModelScope.launch {
            while (isActive) {
                delay((60_000f / sketchState.bpm).toLong())
                sketchState = sketchState.copy(
                    currentBeatIndex = (sketchState.currentBeatIndex + 1) % sketchState.totalBeats
                )
            }
        }
    }

    private fun stopBeatClock() {
        beatClockJob?.cancel()
        beatClockJob = null
    }

    // ── Recording ─────────────────────────────────────────────────────────────

    fun startCountIn() {
        val trackId = sketchState.activeTrackId
            ?: sketchState.tracks.firstOrNull()?.id
            ?: return

        if (sketchState.isPlaying) {
            beatPlayer.stopPlayback()
            sketchState = sketchState.copy(isPlaying = false)
        }
        stopBeatClock()
        countInJob?.cancel()

        sketchState = sketchState.copy(
            recordingState  = RecordingState.COUNT_IN,
            countInRemaining = COUNT_IN_BEATS
        )

        if (isMetronomeEnabled) metronome.start(sketchState.bpm, sketchState.beatsPerMeasure)

        val startBeat = sketchState.currentBeatIndex

        countInJob = viewModelScope.launch {
            repeat(COUNT_IN_BEATS) { i ->
                delay((60_000f / sketchState.bpm).toLong())
                sketchState = sketchState.copy(countInRemaining = COUNT_IN_BEATS - i - 1)
            }
            // All 4 count-in beats done. Start recording from the selected beat.
            sketchState = sketchState.copy(
                recordingState   = RecordingState.RECORDING,
                countInRemaining = 0,
                currentBeatIndex = startBeat
            )
            beatRecorder.startRecording(trackId, sketchState.bpm, startBeat) { committedBeat ->
                markBeatRecorded(trackId, committedBeat)
            }
            startBeatClock()
        }
    }

    fun stopRecording() {
        countInJob?.cancel()
        countInJob = null
        stopBeatClock()
        beatRecorder.stopRecording()
        metronome.stop()
        sketchState = sketchState.copy(
            isPlaying        = false,
            recordingState   = RecordingState.IDLE,
            countInRemaining = 0
        )
    }

    // ── Beat selection ────────────────────────────────────────────────────────

    fun setCurrentBeat(index: Int) {
        sketchState = sketchState.copy(currentBeatIndex = index)
    }

    fun onBeatSelected(trackId: String, beatIndex: Int) {
        sketchState = sketchState.copy(
            tracks = sketchState.tracks.map { track ->
                if (track.id != trackId) return@map track
                track.copy(beats = track.beats.map { beat ->
                    if (beat.index == beatIndex)
                        beat.copy(state = if (beat.state == BeatState.RECORDED) BeatState.EMPTY else BeatState.RECORDED)
                    else beat
                })
            },
            currentBeatIndex = beatIndex,
            activeTrackId    = trackId
        )
    }

    // ── Tap tempo ─────────────────────────────────────────────────────────────

    fun onTap() {
        val now  = System.currentTimeMillis()
        val prev = lastTapTimestampMillis
        if (prev == null) { lastTapTimestampMillis = now; return }
        val gap = now - prev
        if (gap in 1L..1999L) sketchState = sketchState.copy(bpm = 60000f / gap.toFloat())
        lastTapTimestampMillis = now
    }

    // ── Claude ────────────────────────────────────────────────────────────────

    fun requestClaude(prompt: String) {
        if (prompt.isBlank()) { claudeError = "Prompt must not be blank."; return }
        viewModelScope.launch {
            isClaudeLoading = true
            claudeError = null
            claudeProxyClient.sendUserMessage(prompt)
                .onSuccess { claudeReply = it }
                .onFailure { claudeError = it.message ?: "Unknown error." }
            isClaudeLoading = false
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private fun markBeatRecorded(trackId: String, beatIndex: Int) {
        val tracks = sketchState.tracks
        if (beatIndex > (tracks.firstOrNull()?.beats?.lastIndex ?: return)) return
        sketchState = sketchState.copy(
            tracks = tracks.map { track ->
                if (track.id != trackId) return@map track
                track.copy(beats = track.beats.map { beat ->
                    if (beat.index == beatIndex) beat.copy(state = BeatState.RECORDED) else beat
                })
            }
        )
    }

    override fun onCleared() {
        super.onCleared()
        beatRecorder.stopRecording()
        beatPlayer.stopPlayback()
        metronome.stop()
    }

    // ── Init ──────────────────────────────────────────────────────────────────

    private fun createInitialState(): SketchState {
        val total = 16
        val id    = UUID.randomUUID().toString()
        return SketchState(
            tracks           = listOf(Track(id, "Track 1", List(total) { bi -> Beat(bi, id) })),
            currentBeatIndex = 0,
            isPlaying        = false,
            totalBeats       = total,
            activeTrackId    = id   // default active track is track 1
        )
    }
}
