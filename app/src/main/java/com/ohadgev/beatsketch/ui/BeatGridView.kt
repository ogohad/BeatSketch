package com.ohadgev.beatsketch.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ohadgev.beatsketch.model.Beat
import com.ohadgev.beatsketch.model.BeatState
import com.ohadgev.beatsketch.model.RecordingState
import com.ohadgev.beatsketch.model.SketchState
import com.ohadgev.beatsketch.model.Track
import com.ohadgev.beatsketch.ui.theme.BeatActive
import com.ohadgev.beatsketch.ui.theme.BeatEmpty
import com.ohadgev.beatsketch.ui.theme.BeatRecorded
import com.ohadgev.beatsketch.ui.theme.BeatSketchTheme

private val TrackBar        = BeatEmpty
private val TrackRecorded   = BeatRecorded
private val TrackPlayhead   = BeatActive
private val NotchDownbeat   = Color(0xFF4A6090)
private val NotchDownbeatOn = BeatActive
private val NotchOffbeat    = Color(0xFF2E2E42)

@Composable
fun BeatGridView(
    sketchState: SketchState,
    onBeatSelected: (trackId: String, beatIndex: Int) -> Unit,
    onAddTrack: () -> Unit,
    modifier: Modifier = Modifier
) {
    // During count-in the playhead stays off the track so the user
    // can clearly see when recording actually begins.
    val displayBeat = if (sketchState.recordingState == RecordingState.COUNT_IN) -1
                      else sketchState.currentBeatIndex

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        sketchState.tracks.forEach { track ->
            TrackLane(
                track            = track,
                currentBeatIndex = displayBeat,
                isActiveTrack    = track.id == sketchState.activeTrackId,
                beatsPerMeasure  = sketchState.beatsPerMeasure,
                onBeatSelected   = onBeatSelected
            )
        }

        // "+" button — visible in IDLE when fewer than 4 tracks
        if (sketchState.tracks.size < 4 && sketchState.recordingState == RecordingState.IDLE) {
            AddTrackButton(onClick = onAddTrack)
        }
    }
}

@Composable
private fun AddTrackButton(onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clickable(onClick = onClick),
        color = Color.Transparent,
        shape = RoundedCornerShape(8.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text  = "+",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun TrackLane(
    track: Track,
    currentBeatIndex: Int,
    isActiveTrack: Boolean,
    beatsPerMeasure: Int,
    onBeatSelected: (trackId: String, beatIndex: Int) -> Unit
) {
    val numBeats = track.beats.size.coerceAtLeast(1)

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text  = track.name,
            style = MaterialTheme.typography.labelMedium,
            color = if (isActiveTrack) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
        )
        Spacer(Modifier.height(6.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .pointerInput(track.id, numBeats) {
                    detectTapGestures { tap ->
                        val beat = (tap.x / (size.width.toFloat() / numBeats))
                            .toInt()
                            .coerceIn(0, numBeats - 1)
                        onBeatSelected(track.id, beat)
                    }
                }
        ) {
            val w     = size.width
            val h     = size.height
            val beatW = w / numBeats

            val barH         = h * 0.18f
            val barTop       = (h - barH) / 2f
            val downNotchH   = h * 0.72f
            val offNotchH    = h * 0.28f
            val downNotchTop = (h - downNotchH) / 2f
            val offNotchTop  = (h - offNotchH) / 2f

            // Bar background
            drawRect(color = TrackBar, topLeft = Offset(0f, barTop), size = Size(w, barH))

            // Recorded segments
            track.beats.forEach { beat ->
                if (beat.state == BeatState.RECORDED) {
                    drawRect(
                        color     = TrackRecorded,
                        topLeft   = Offset(beat.index * beatW, barTop),
                        size      = Size(beatW, barH)
                    )
                }
            }

            // Playhead — only when currentBeatIndex is valid (suppressed during count-in)
            if (currentBeatIndex in 0 until numBeats) {
                drawRect(
                    color   = TrackPlayhead,
                    topLeft = Offset(currentBeatIndex * beatW, barTop),
                    size    = Size(beatW, barH)
                )
            }

            // Notches at every beat boundary
            for (i in 0..numBeats) {
                val x          = i * beatW
                val isDownbeat = i % beatsPerMeasure == 0
                val isLit      = isDownbeat && i < numBeats && i == currentBeatIndex
                val notchTop   = if (isDownbeat) downNotchTop else offNotchTop
                val notchH     = if (isDownbeat) downNotchH   else offNotchH
                val color      = when {
                    isLit      -> NotchDownbeatOn
                    isDownbeat -> NotchDownbeat
                    else       -> NotchOffbeat
                }
                drawLine(
                    color       = color,
                    start       = Offset(x, notchTop),
                    end         = Offset(x, notchTop + notchH),
                    strokeWidth = if (isDownbeat) 2.5f else 1.5f
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 380, backgroundColor = 0xFF1A1A1F)
@Composable
private fun BeatGridPreview() {
    BeatSketchTheme {
        BeatGridView(
            sketchState = SketchState(
                tracks = listOf(
                    Track("t1", "Track 1", List(16) { i ->
                        Beat(i, "t1", if (i < 6) BeatState.RECORDED else BeatState.EMPTY)
                    }),
                    Track("t2", "Track 2", List(16) { i -> Beat(i, "t2") })
                ),
                currentBeatIndex = 4,
                isPlaying        = false,
                activeTrackId    = "t1",
                totalBeats       = 16,
                beatsPerMeasure  = 4
            ),
            onBeatSelected = { _, _ -> },
            onAddTrack     = {}
        )
    }
}
