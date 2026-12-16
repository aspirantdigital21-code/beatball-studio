# Build 126 first corrective candidate (not completed)

Base: Build 125, 0a0f9929cf1814195a586ab7662dfb1dc380feb5.

This incremental candidate preserves existing test files. It aligns duration constants for the current in-memory budget, removes the independent beat-analysis cutoff, adds explicit long-source rejection where metadata is available, introduces decoded PTS placement, locks the first authoritative playback anchor, bounds layout searches with an explicit failure instead of an unbounded loop, clamps scene time, normalizes AAC passthrough PTS, and improves export-service cancellation signaling.

Remaining gate items: real 300-second streaming support; long Demucs selection chunk orchestration and timestamp-preserving merge; AAC encoder priming/edit-list verification on devices; full resource cleanup around exporter initialization and generated audio ownership; session-scoped engine options; safe deterministic layout recovery; stereo/foley and export tests using real codecs. No claim of completed milestone, device testing, or later roadmap builds.

Existing Android Actions workflow runs debug and release unit tests using installed Gradle 8.7; repository has no checked-in gradlew wrapper.

## Second corrective candidate
300-second duration policy; bounded PCM buffers (128 MiB per PCM allocation); disk-backed 30-second source staging and existing overlap-add neural windows with durable inference checkpoints; widened saved-piano, WAV and MP3 limits; session-derived physics settings; deterministic outward placement fallback; stereo foley and export; generated audio leases; metadata-based gapless trim and normalized packet timestamps. Device tests are still required for codec-specific delay/padding, exact boundaries, peak memory, cancellation and A/V sync. Source staging can be restarted after interruption before the first inference checkpoint. A 300-second selection on low-memory devices is not guaranteed.

Follow-up: corrected session option type import, removed remaining multi-stem arrangement cap, handled sub-half-second final staging chunks, bounded PCM growth, and moved exporter resource acquisition under a cleanup stack. CI must pass for this exact commit. Actual AAC encoder priming and muxer edit-list behavior remain device-verification items, not proven by JVM tests.
