package com.ohadgev.beatsketch

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ohadgev.beatsketch.model.Beat
import com.ohadgev.beatsketch.model.BeatState
import com.ohadgev.beatsketch.model.RecordingState
import com.ohadgev.beatsketch.model.SketchState
import com.ohadgev.beatsketch.model.Track
import com.ohadgev.beatsketch.ui.BeatGridView
import com.ohadgev.beatsketch.ui.theme.BeatSketchTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { BeatSketchTheme { BeatSketchApp() } }
    }
}

@Composable
private fun BeatSketchApp(viewModel: SketchViewModel = viewModel()) {
    val context = LocalContext.current
    var hasMicPermission by remember {
        mutableStateOf(
            context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasMicPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasMicPermission) permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    BeatSketchContent(
        sketchState        = viewModel.sketchState,
        onBeatSelected     = viewModel::onBeatSelected,
        tempoLabel         = viewModel.tempoLabel,
        onTap              = viewModel::onTap,
        onPlayToggle       = { viewModel.setPlaying(!viewModel.sketchState.isPlaying) },
        onRecordToggle     = {
            if (viewModel.sketchState.recordingState == RecordingState.IDLE)
                viewModel.startCountIn()
            else
                viewModel.stopRecording()
        },
        onCycleTotalBeats       = viewModel::cycleTotalBeats,
        onCycleBeatsPerMeasure  = viewModel::cycleBeatsPerMeasure,
        onAddTrack              = viewModel::addTrack,
        hasMicPermission        = hasMicPermission,
        isMetronomeEnabled      = viewModel.isMetronomeEnabled,
        onToggleMetronome       = viewModel::toggleMetronome
    )
}

@Composable
private fun BeatSketchContent(
    sketchState       : SketchState,
    onBeatSelected    : (trackId: String, beatIndex: Int) -> Unit,
    tempoLabel        : String,
    onTap             : () -> Unit,
    onPlayToggle      : () -> Unit,
    onRecordToggle    : () -> Unit,
    onCycleTotalBeats      : () -> Unit,
    onCycleBeatsPerMeasure : () -> Unit,
    onAddTrack             : () -> Unit,
    hasMicPermission       : Boolean = true,
    isMetronomeEnabled     : Boolean = true,
    onToggleMetronome      : () -> Unit = {}
) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            // ── Transport row ─────────────────────────────────────────────────
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left: TAP + BPM
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = onTap, modifier = Modifier.height(52.dp)) {
                        Text("TAP", style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        tempoLabel,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                // Right: PLAY + metronome toggle
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onToggleMetronome) {
                        Text(
                            text  = "♩",
                            style = MaterialTheme.typography.titleLarge,
                            color = if (isMetronomeEnabled)
                                MaterialTheme.colorScheme.primary
                            else
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Button(
                        onClick  = onPlayToggle,
                        enabled  = sketchState.recordingState == RecordingState.IDLE,
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text(
                            if (sketchState.isPlaying) "STOP" else "PLAY",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // ── Recording row ─────────────────────────────────────────────────
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick  = onRecordToggle,
                    enabled  = !sketchState.isPlaying && hasMicPermission,
                    modifier = Modifier.height(52.dp),
                    colors   = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = if (sketchState.recordingState == RecordingState.RECORDING)
                            MaterialTheme.colorScheme.error
                        else
                            MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text(
                        if (sketchState.recordingState == RecordingState.IDLE) "REC" else "STOP",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Spacer(Modifier.width(16.dp))

                when (sketchState.recordingState) {

                    RecordingState.IDLE -> {
                        TextButton(onClick = onCycleTotalBeats) {
                            Text(
                                "${sketchState.totalBeats} beats",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        TextButton(onClick = onCycleBeatsPerMeasure) {
                            Text(
                                "÷${sketchState.beatsPerMeasure}",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    RecordingState.COUNT_IN -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            repeat(4) { i ->
                                val lit = i < sketchState.countInRemaining
                                Box(
                                    modifier = Modifier
                                        .size(if (lit) 18.dp else 14.dp)
                                        .background(
                                            color = if (lit)
                                                MaterialTheme.colorScheme.primary
                                            else
                                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                                            shape = CircleShape
                                        )
                                )
                            }
                        }
                    }

                    RecordingState.RECORDING -> {
                        Text(
                            text  = "● REC",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            // ── Beat grid ─────────────────────────────────────────────────────
            BeatGridView(
                sketchState    = sketchState,
                onBeatSelected = onBeatSelected,
                onAddTrack     = onAddTrack,
                modifier       = Modifier.fillMaxWidth()
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun BeatSketchPreview() {
    val id = "t1"
    BeatSketchTheme {
        BeatSketchContent(
            sketchState = SketchState(
                tracks = listOf(
                    Track(id, "Track 1", List(16) { i ->
                        Beat(i, id, if (i < 8) BeatState.RECORDED else BeatState.EMPTY)
                    })
                ),
                currentBeatIndex = 4,
                isPlaying        = false,
                activeTrackId    = id,
                totalBeats       = 16
            ),
            onBeatSelected    = { _, _ -> },
            tempoLabel        = "120 BPM",
            onTap             = {},
            onPlayToggle      = {},
            onRecordToggle    = {},
            onCycleTotalBeats      = {},
            onCycleBeatsPerMeasure = {},
            onAddTrack             = {}
        )
    }
}
