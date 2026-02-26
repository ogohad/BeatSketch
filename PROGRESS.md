# BeatSketch — Progress Log

---

## Completed

### Audio Engine
- AudioChunkRepository — thread-safe PCM storage keyed by trackId:beatIndex
- BeatRecorder — AudioRecord wrapper, sample-counted beat boundaries (44100 Hz mono PCM_16BIT)
- BeatPlayer — AudioTrack streaming playback, 1-beat buffer for natural audio-visual sync
- 5ms half-cosine fade-in/fade-out at chunk edges to prevent clicks
- Multi-track mixdown (sample-sum, clamped to Short range)
- RECORD_AUDIO runtime permission

### Metronome
- Synthetic click generation (decaying sine wave)
- High click on downbeat (1800 Hz), low click on offbeats (900 Hz)
- Runs on dedicated thread using AudioTrack streaming (audio-clock accurate)
- On/off toggle (quarter note button) — persists across record/play sessions
- Plays during count-in, recording, and playback

### Beat Grid
- Canvas-based ruler track (no boxes)
- Tall downbeat notches, short offbeat notches
- Blue recorded segments, white playhead
- Notch lights up when playhead lands on downbeat
- Count-in suppresses playhead (track stays blank until recording starts)
- Configurable beatsPerMeasure (2/3/4/5/6) for downbeat accent spacing

### UI / Dark Theme
- Forced dark theme (no dynamic color override)
- Custom color palette: dark navy background, soft blue primary, teal secondary
- Compact pill-shaped buttons (TAP, REC, PLAY, STOP)
- BPM displayed large in transport row
- REC button turns red while recording

### Multi-Track
- Start with 1 track, + button adds up to 4 tracks
- Active track highlighted in primary color
- Each track has its own beat lane in the grid

### Tap Tempo
- Two-tap BPM detection, clamped to 30-1999ms gap

### Beat-Select Record
- Tap any beat on the ruler to set start position
- REC begins recording from that beat index (not always from beat 1)
- Count-in dots drain right-to-left before recording starts

### Loop Settings
- Total beats: cycles 4 / 8 / 16 / 32
- Beats per measure (downbeat grouping): cycles 2 / 3 / 4 / 5 / 6

---

## Known Issues
- Visual beat clock during recording uses coroutine delay() which can drift vs the audio thread
- Metronome sync to visual beat is approximate (independent clocks)
- Emulator has no real mic — test on real device for audio

---

## Next Up
- Fix beat-accurate visual sync during recording
- Per-track volume / mute
- Waveform preview on recorded beats
- Export to WAV
