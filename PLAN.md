# BeatSketch — Roadmap

A musician-first Android beat sketchpad. Record melody/harmony ideas by beat, loop them, and layer tracks — no music theory knowledge required.

---

## Branch Strategy

Each feature lives on its own branch, merged into `main` when stable.

| Branch | Description |
|---|---|
| `main` | Stable, working builds only |
| `feature/audio-engine` | AudioRecord/AudioTrack pipeline, beat-accurate recording |
| `feature/metronome` | Click track with downbeat accent and on/off toggle |
| `feature/beat-grid` | Canvas ruler UI, notches, playhead, recorded segments |
| `feature/ui-dark-theme` | Dark theme, layout polish, button design |
| `feature/multi-track` | Up to 4 tracks, add-track button, active track selection |
| `feature/tap-tempo` | Tap BPM detection |
| `feature/beat-select-record` | Tap a beat position, REC starts from there |
| `feature/ai-assistant` | Claude API integration for musical suggestions |
| `feature/export` | Export mix as WAV/MP3 |
| `feature/track-naming` | Rename tracks, assign instrument labels |
| `feature/undo` | Undo last recording per track |

---

## Planned Features (Backlog)

### Core Audio
- [ ] Fix beat-accurate visual sync during recording (coroutine clock drifts vs audio thread)
- [ ] Punch-in recording (overwrite a specific beat range only)
- [ ] Per-track volume control
- [ ] Per-track mute/solo
- [ ] Export mix to WAV file

### UI / UX
- [ ] Track renaming (long-press label)
- [ ] Waveform preview on recorded beats (amplitude envelope)
- [ ] Horizontal scroll for long loops (32+ beats)
- [ ] Onboarding / first-run tips

### Metronome
- [ ] Selectable click sound (woodblock, beep, rimshot)
- [ ] Metronome-only mode (no recording)

### AI
- [ ] Claude integration: describe a mood, get chord/rhythm suggestions
- [ ] Auto-quantize recorded beats to nearest grid position
