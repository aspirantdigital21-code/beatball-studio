# BeatBall Studio — Phase 1a candidate

Offline native Android port of the supplied BeatBall web prototype. The JVM DSP/timeline smoke check passed locally. Android CI must pass before release.

## Folder map
- audio/: PCM decoding, FFT, flux detection, playback clock.
- engine/: seeded pad layout, parabola, precomputed camera smoothing.
- render/: Canvas view, renderer, pad, ball, trail and deterministic particles.
- render/backgrounds/: initial Tiles implementation.
- theme/themes/: original Diwali palette; full style interfaces and registry are deferred to Phase 1b.
- app/src/test/: JUnit click track, silence, exact contact and camera seek checks.
- .github/workflows/android.yml: Gradle 8.7 CI, JDK 17, private debug release APK.
- tools/termux/: install and status helpers.

## Reference parity decisions
The JavaScript threshold uses a local mean (exclusive right endpoint) and global standard deviation; the port follows the actual implementation. The LCG uses unsigned 32-bit arithmetic and both original heading limits. Camera replay is sampled at 60 Hz and interpolated; particles and shake are deterministic instead of using frame-mutated state and random draws. Canvas uses a single-center gradient approximation to the original two-center HTML gradient. The pad draw cap is 30 rather than the original 33. Phase 1a is a plain Diwali theme; full theme/background extension interfaces and documentation will follow Phase 1b after a green CI gate.

## Verify
Run gradle testDebugUnitTest assembleDebug --stacktrace.

The committed debug key is for development only. Do not use it for production releases. Preserve the same key for later debug updates.

## APK distribution
CI runs unit tests and assembles the signed debug APK, then publishes it as a private GitHub prerelease tagged ci-debug-<run-id>. Actions artifact upload is disabled to avoid storage quota failures. The workflow verifies a nonempty APK asset and fails if build, tests or release delivery fails. Debug release tags are not milestone tags. Releases do not expire automatically; remove obsolete debug releases manually if desired. tools/termux/get_apk.sh accepts an optional run ID and downloads the corresponding release APK. CI uses its ephemeral GitHub token with repository contents write permission.
