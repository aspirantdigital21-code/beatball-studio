# BeatBall Studio — Phase 1a candidate

Offline native Android port of the supplied BeatBall web prototype. The JVM DSP/timeline smoke check passed locally. Android CI must pass before release.

## Folder map
- audio/: PCM decoding, FFT, flux detection, playback clock.
- engine/: seeded pad layout, parabola, precomputed camera smoothing.
- render/: Canvas view, renderer, pad, ball, trail and deterministic particles.
- render/backgrounds/: initial Tiles implementation.
- theme/themes/: original Diwali palette; full style interfaces and registry are deferred to Phase 1b.
- app/src/test/: JUnit click track, silence, exact contact and camera seek checks.
- .github/workflows/android.yml: Gradle 8.7 CI, JDK 17, APK artifact.
- tools/termux/: install and status helpers.

## Reference parity decisions
The JavaScript threshold uses a local mean (exclusive right endpoint) and global standard deviation; the port follows the actual implementation. The LCG uses unsigned 32-bit arithmetic and both original heading limits. Camera replay is sampled at 60 Hz and interpolated; particles and shake are deterministic instead of using frame-mutated state and random draws. Canvas uses a single-center gradient approximation to the original two-center HTML gradient. The pad draw cap is 30 rather than the original 33. Phase 1a is a plain Diwali theme; full theme/background extension interfaces and documentation will follow Phase 1b after a green CI gate.

## Verify
Run gradle testDebugUnitTest assembleDebug --stacktrace.

The committed debug key is for development only. Do not use it for production releases. Preserve the same key for later debug updates.

## APK distribution fallback
CI first attempts the standard BeatBall-debug Actions artifact (14-day retention). If GitHub refuses artifact storage, the successful build publishes app-debug.apk in a private prerelease tagged ci-debug-<run-id>. It verifies a nonempty release asset; the workflow fails if both distribution methods fail. These debug tags are not milestone tags. Releases do not inherit the artifact's 14-day expiry; remove obsolete debug releases manually if desired. tools/termux/get_apk.sh accepts an optional run ID and tries both download paths. No extra tokens or billing changes are required; CI uses the ephemeral GitHub token with repository contents write permission.
