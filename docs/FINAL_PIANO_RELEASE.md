# BeatBall consolidated piano release candidate — Build 123

Preserves Build 122 and previous working features. New: fixed Basic Pitch
frame-grid coverage, durable six-stem separation checkpoints, source/piano
session libraries, cache maintenance, YAMNet descriptive classifier, local
192 kbps LAME MP3 export, low-memory and thermal guards.

## Usage

Create > AI Song to Piano Studio. Basic Pitch is bundled. Demucs still
requires its optional verified model. Saved stem library reopens any
completed separation; Resume incomplete separation resumes the last durable
chunk of a selected pending job. Discard removes only that incomplete job.
The storage cleanup does not remove valid separation checkpoints or completed
projects. Saved piano projects opens any committed project or exports MP3.
The lossless WAV is always the timing authority for animation. YAMNet classifies
a selected stem and does not modify transcription notes.

## Third-party components

- YAMNet: Google MediaPipe TFLite model (Apache-2.0 model distribution),
  AudioSet class labels (CC BY-SA 4.0). Source:
  https://storage.googleapis.com/mediapipe-models/audio_classifier/yamnet/float32/latest/yamnet.tflite
  Model asset and original embedded label list are verified in CI.
- LAME 3.100: LGPL, encoder-only portable build, dynamically linked as
  libbeatball_lame.so. Original source archive and COPYING included in APK
  under assets/piano/licenses (lame-3.100-source.bin is the original tar.gz bytes; rename before extraction). Source download pinned by SHA-256. Build
  instructions: after installing the pinned Android NDK, run
  bash tools/piano/prepare_lame.sh then Gradle. Users may replace/rebuild
  the library under its license; debugging modifications is permitted.
  No decoder or proprietary MP3 API is used.
- Existing Basic Pitch, Demucs, Salamander and TinySoundFont notices retained.

## Limits and validation

This is a private signed release candidate, not a verified public production
release. YourMT3+, Aria-AMT and ByteDance remain external model workflows.
No native Android runtime for those models is claimed. Demucs selections
remain capped at 30 seconds and 1.2 GiB initial available memory; inference
can only cancel between native chunks. Checkpoints begin after decoded audio
is saved. A crash before that point requires starting again. The app may
still be killed under memory pressure; thermal guards are not a guarantee.
MP3 is an export format, not the sample-accurate master.
All model and native smoke checks and debug/release unit tests must pass
before the CI publishes APKs. Physical Android performance, full process
death recovery, reference audio accuracy and actual video sync must be tested
on devices; host CI does not establish them.
