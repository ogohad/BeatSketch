# BeatSketch — Complete Technical Brief

This document is the single source of truth for an AI coding agent working on this codebase. It is self-sufficient: no external guidance is needed. Read this before touching any code.

---

## App Vision

BeatSketch is a musician-first mobile sketchpad where music is recorded, edited, and navigated by **beat index**, not by time. The fundamental unit is one beat. There are no waveforms, no time sliders, no seconds anywhere in the UI.

The core problem: trained musicians think in beats and pulse. Existing recording apps force time-based recording, long takes, trimming, and post-editing. That breaks musical flow, especially for harmony, counterpoint, and layered ideas. BeatSketch removes that friction entirely.

---

## What This Is NOT

- Not a DAW.
- Not a looper pedal clone.
- Not a notation app.
- Not a content creation tool.
- No waveform editing, no time-domain UI, no seconds.

Violating any of these is a design failure, not a feature.

---

## Core Principles (Non-Negotiable)

1. **Tempo is set by tap-tempo.** The last two taps within 2000 ms define BPM. No manual BPM entry.
2. **One beat is the fundamental unit of time.** All recording, editing, and navigation operates on beat indices.
3. **Phrase length is never defined upfront.** Beats form a growing, open-ended timeline. The grid follows the musician.
4. **Audio is stored as discrete per-beat chunks.** Combined at playback; never merged into a single file during editing.
5. **Each beat is individually addressable.** The user can tap any beat index, press record, and overwrite from that point forward. Beats before that index are untouched.
6. **Multiple tracks share one beat grid aligned by index.** Beat 5 on Track 1 plays simultaneously with Beat 5 on Track 2.
7. **The grid follows the user, not judges them.** Accuracy matters; forgiveness and correction matter more.

---

## Recording Flow (Target UX — Not Yet Built)

1. User taps tempo until BPM feels right.
2. User selects count-in length (2–3 beats).
3. App plays N silent (or click) count-in beats using the beat clock.
4. Recording starts exactly on the next beat boundary.
5. Audio is captured continuously from the microphone but committed one beat at a time using beat-boundary timestamps from the audio thread.
6. Beat cells fill visually as each beat completes.
7. Phrase ends when the user stops recording. Beat count is whatever was recorded.
8. Playback loops over all recorded beats.

---

## Editing Model (Target UX — Not Yet Built)

- User taps any beat index → that beat becomes selected.
- User presses record → re-recording begins from that beat index onward.
- All beats at indices before the selected one are preserved exactly.
- All beats from the selected index onward are overwritten as new recording happens.
- No cutting, trimming, snapping, or waveforms. Ever.

---

## Layering Model (Target UX — Not Yet Built)

- Multiple tracks (rows) share the same beat grid.
- Each track is recorded independently but aligned by beat index.
- All tracks loop over the same beat count (the longest recorded track or a shared project length).
- Designed for melody, harmony, and counterpoint — not effects or performance polish.

---

## Data Model (As Implemented)

File: `app/src/main/java/com/ohadgev/beatsketch/model/SketchModels.kt`

```kotlin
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
    val countInBeats: Int = 2,
    val countInRemaining: Int = 0
)
```

**Critical note on `BeatState.ACTIVE`:** This value exists in the enum and appears in preview sample data, but it is **never written to a `Beat` during runtime interaction**. The active/playhead appearance is derived at render time by comparing `beat.index == currentBeatIndex`. Do not write `ACTIVE` to beat state in any new code.

**Critical note on audio:** The current model has no audio field. When audio recording is implemented, the storage unit is a per-beat PCM chunk. The model will need a new type (e.g., `BeatAudio`) associated with each `(trackId, beatIndex)` pair — stored outside `SketchState` (e.g., in a file-backed repository) to avoid holding raw PCM in Compose state.

---

## Architecture (As Implemented)

### ViewModel (`SketchViewModel`)

- Single `SketchViewModel` owns all mutable UI state.
- State is exposed as `var sketchState by mutableStateOf(...)` — Compose-observable, private setter.
- `createInitialState()` creates 3 tracks × 16 beats, all `EMPTY`, playhead at 0, `isPlaying = false`, BPM 120.
- `onBeatSelected(trackId, beatIndex)` toggles the tapped beat between `EMPTY` and `RECORDED` and sets `currentBeatIndex = beatIndex`.
- `onTap()` records tap timestamps via `System.currentTimeMillis()`. If the gap between the last two taps is in `1..1999 ms`, BPM is set to `60000f / gap`. Any gap outside that window resets the sequence.
- `tempoLabel` is a computed `get()` property: `"${sketchState.bpm.roundToInt()} BPM"`.
- `setPlaying(isPlaying)` updates the flag and starts or stops the beat clock coroutine.
- `startBeatClock()` launches a `viewModelScope` coroutine. Each iteration: reads current BPM, delays `(60_000f / bpm).toLong()` ms, then advances `currentBeatIndex` by 1 wrapping at sequence length.
- `stopBeatClock()` cancels the `Job` and nulls the reference.
- `startCountIn()` stops any active playback, cancels the beat clock, captures `countInBeats`, sets state to `COUNT_IN` with `countInRemaining = beats`, then launches `countInJob`: a coroutine that delays one beat per iteration (reading BPM fresh each time), decrements `countInRemaining`, and on completion transitions to `RECORDING` and calls `startBeatClock()`.
- `stopRecording()` cancels `countInJob`, stops the beat clock, and resets state to `IDLE` from any state.
- `toggleCountInBeats()` cycles `countInBeats` between 2 and 3, only when `IDLE`.
- `requestClaude(prompt)` sends a prompt to the Claude proxy via `ClaudeProxyClient`, updating `isClaudeLoading`, `claudeReply`, `claudeError`.

### Beat Grid (`BeatGridView`)

- `BeatGridView` takes `SketchState` and `onBeatSelected`.
- One `rememberLazyListState()` is created and shared across all track `LazyRow`s so horizontal scroll is synchronized.
- Each `BeatCell` is a rounded `Surface` whose background color is computed: current beat → `BeatActive`; non-current `RECORDED` → `BeatRecorded`; otherwise → `BeatEmpty`.
- Active elevation (`6.dp`) on the current beat cell; `2.dp` elsewhere.

### Main Screen (`MainActivity`)

- `BeatSketchApp` wires `SketchViewModel` into `BeatSketchContent`.
- **Playback row:** TAP button → `onTap()`; tempo label; PLAY/STOP button → `onPlayToggle()`. PLAY is disabled when `recordingState != IDLE`.
- **Recording row:** REC/STOP button (disabled when `isPlaying`) → `onRecordToggle()`; count-in length `TextButton` showing `"N beats"` (visible only when `IDLE`) → `onCountInBeatsToggle()`; large countdown number (`displayMedium`) when `COUNT_IN`; `"● REC"` label when `RECORDING`.
- `onRecordToggle` calls `startCountIn()` when `IDLE`, `stopRecording()` otherwise.

### Claude Proxy (`ClaudeProxyClient`)

- HTTP client posting `{ prompt, maxTokens }` to a local Node.js proxy (`/api/claude`).
- Auth via `x-proxy-token` header (from `BuildConfig`). API key lives only in `proxy/.env`.
- 15 s connect / 45 s read timeouts.
- Proxy setup documented in `CLAUDE_PROXY_SETUP.md`.

---

## Full Build Roadmap

| # | Feature | Status |
|---|---------|--------|
| 1 | Data models (`SketchState`, `Track`, `Beat`, `BeatState`) | ✅ Done |
| 2 | Beat grid UI with synchronized horizontal scroll | ✅ Done |
| 3 | Tap-tempo logic and BPM label | ✅ Done |
| 4 | Beat clock — coroutine advances `currentBeatIndex` at BPM rate | ✅ Done |
| 5 | PLAY/STOP button wired to beat clock | ✅ Done |
| 6 | Count-in — N silent beats before recording, UI countdown | ✅ Done |
| 7 | Audio recording — mic → per-beat PCM chunks via `AudioRecord` | Not started |
| 8 | Playback — mix per-beat chunks across tracks via `AudioTrack` | Not started |
| 9 | Beat re-recording — select beat index, overwrite forward | Not started |
| 10 | Track management — add/remove tracks, per-track mute | Not started |
| 11 | AI beat alignment (post-v1) — post-hoc drift correction, always user-adjustable | Not started |

---

## Key Technical Warnings for the Coding Agent

### Audio beat boundary splicing is the hardest problem
Do not hard-cut PCM at a sample-exact beat boundary. Use overlapping chunks with short crossfades (e.g., 5–10 ms half-cosine fade out/in at each boundary). Hard cuts produce clicks, especially on non-zero-crossing audio.

### Audio latency must be measured and compensated
Use `AudioRecord` with the minimum buffer size (`AudioRecord.getMinBufferSize`). Stamp beat-start times from the **audio thread**, not the UI thread or coroutine. The UI coroutine beat clock is for visual playhead advancement only — it is not the authoritative time source for audio segmentation.

### Beat clock uses coroutine delay, not Handler or Timer
The existing `startBeatClock()` uses `viewModelScope.launch` + `delay()`. Keep it that way. Do not replace with `Handler.postDelayed` or `java.util.Timer`.

### BPM is locked per session for v1
Do not allow BPM to change while playback or recording is active. If the user taps tempo during playback, queue the change for the next play start. This avoids beat-length mismatches between existing and new chunks.

### Never let AI alignment be authoritative
When beat alignment is implemented, always expose a per-beat adjustment UI. The AI proposes; the user confirms or overrides. Do not silently shift audio.

### Do not write `BeatState.ACTIVE` to beat data
Active/playhead state is always derived from `currentBeatIndex` at render time. Writing `ACTIVE` to a `Beat` in `SketchState` would create a second source of truth and break the rendering model.

### Keep audio data out of `SketchState`
Raw PCM or file references must not live inside `mutableStateOf`. Put audio chunk references in a separate repository class (backed by files or a byte cache) keyed by `(trackId, beatIndex)`. The ViewModel holds a reference to the repository; `SketchState` holds only UI/playback state.
