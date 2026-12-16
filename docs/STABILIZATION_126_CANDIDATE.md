# Build 126 first corrective candidate (not completed)

Base: Build 125, 0a0f9929cf1814195a586ab7662dfb1dc380feb5.

This incremental candidate preserves existing test files. It aligns duration constants for the current in-memory budget, removes the independent beat-analysis cutoff, adds explicit long-source rejection where metadata is available, introduces decoded PTS placement, locks the first authoritative playback anchor, bounds layout searches with an explicit failure instead of an unbounded loop, clamps scene time, normalizes AAC passthrough PTS, and improves export-service cancellation signaling.

Remaining gate items: real 300-second streaming support; long Demucs selection chunk orchestration and timestamp-preserving merge; AAC encoder priming/edit-list verification on devices; full resource cleanup around exporter initialization and generated audio ownership; session-scoped engine options; safe deterministic layout recovery; stereo/foley and export tests using real codecs. No claim of completed milestone, device testing, or later roadmap builds.

Existing Android Actions workflow runs debug and release unit tests using installed Gradle 8.7; repository has no checked-in gradlew wrapper.
