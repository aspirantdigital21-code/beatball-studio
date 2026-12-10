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

## APK distribution and permanent development signing
CI uses the original committed development-only debug keystore, checks its Git blob hash, verifies the APK signature with Android SDK apksigner, and compares the actual signer certificate SHA-256 to the fixed key certificate. CI sets versionCode to the workflow run number (local builds default to 1). Keep applicationId and this key unchanged for updates. This is not a production release signing key.

CI publishes app-debug.apk, SHA256SUMS, signing.txt and build-info.txt as private prerelease ci-debug-<run-id>. No Actions artifacts. Releases do not expire automatically. Build #4 and later support the verified Termux helper: bash tools/termux/get_apk.sh [build-number] (omit number for newest main run). It checks CI success, downloads into a temporary directory, verifies SHA-256, optionally verifies the signature locally if apksigner is installed, then saves in /storage/emulated/0/Download/BeatBall/APK/Build-<number>/ and opens Android installer. Previous builds are not deleted. Build #2 and #3 predate checksum assets.

Build #4 has an empty signer field in build-info.txt because the Android SDK printed a V2 Signer label instead of Signer #1. The updated helper validates its CI signing report against the pinned original certificate and verifies the local APK when apksigner is installed. From build #5, CI supports both formats and explicitly fails on any empty or mismatched fingerprint.

## Phase 1b — movement increment
PathLayout adds classic (reference), auto/free-flow, zigzag, circular, spiral and wave. Nonclassic paths check pad center clearance and cap turns at 1.2 radians; if blocked, jump distance can exceed the original cap to avoid overlap. Timeline timestamps and bounce heights are unchanged. Camera roll is precomputed and time-indexed. Flux strength modulates camera/ball beat pulse. Path seed, sensitivity, offset, zoom and trail length persist locally. Full material and theme system is still pending.

## Premium renderer / theme extension
Each theme defines five independent styles under theme/styles. Add a theme file in theme/themes, register its Theme in ThemeRegistry.all and add localized name resources. Renderers cache gradients when the theme changes, not every frame. A background implements Background; add its enum entry and Renderer.setTheme selection. Diwali uses layered brass plate geometry, a shaded flame sphere, layered additive ribbons, soft contact shadows and deterministic star particles. The path and audio time remain unchanged. Canvas is a 2.5D approximation, not real-time 3D refraction. Only the first curated theme is registered in this increment; additional themes follow after CI.

## Reference-driven path and key refinement
Nonclassic modes use projected ground clearance (90 adjacent, 116 nonadjacent world-projected units) plus original world spacing and bounded turns. Recent trajectory crossing is penalized, not strictly prohibited; circular uses alternating open arcs, wave uses a narrower forward heading, spiral gradually opens, and auto/free flow turn smoothly in multiple directions. A small time-indexed pad visibility window fades past and distant future keys. Diwali now uses curved mechanical enamel/brass keys with axle, support and recessed fasteners. Tile pitch is intentionally 250 rather than 170 for the reference-inspired larger floor panels. Audio timestamps and physics are unchanged. Visuals remain Canvas 2.5D and require device review.

## Five curated themes and variable floors
Registry now includes Diwali, Love, BubbleDream, Action and FireLava. BackgroundRegistry creates seven cached background patterns: mixed tiles, marble, grid, stars, waves, rangoli and bubbles. Auto starts at the theme's preferred floor then cycles every 16 detected beats, with a deterministic 280 ms crossfade; manual selection persists and stays fixed. All floor patterns share the 250-unit ground cells. A background can be added with a new class, registry branch, enum value and localized chooser name. Theme defaults and UI accent are independent of the selected path; beat detection, landing timestamps, signing and download helpers are unchanged. Visual quality and crossfade GPU cost still need physical device testing.

## 3D surface-contact correction
The Filament route lies in XY; height is +Z for every theme. All instrument meshes are placed at a shared top-surface elevation using their scaled geometry, with matching supports. At each beat the marble center is exactly radius above the key, and between beats the timeline parabola increases true Z height. Camera is angled to show the depth. Rails support the sphere at the same contact height; the glass chute is treated as a rounded guide surface, not a hollow collision simulation. Crystal orientation places a vertex at the contact point. JVM tests cover surface height, beat contact, airborne height, recoil continuity and rail tangency. Physical device review is still required.

## Wall-machine spatial model (build 37)
The 3D stage uses X across the wall, Y up, Z out of the wall. The instrument caps rotate -90 degrees about X and tilt up to 22 degrees about Z. The contact anchor is the marble center; cap center offsets include scaled mesh bounds and marble radius. All ball/trail samples share the same wall pose; routes are mirrored vertically when their overall direction rises, and widened 1.32x. Camera views from above/right and shows a modest end pullback (not a full-track reveal). Rails are sampled from the deterministic timeline and use twin guide rods; chute is not yet a hollow collision simulation. Canvas fallback retains its prior layout. JVM tests validate axis, normal, contact and rail formulas; GPU/device verification is still required.

## Compact beat-timed 3D wall motion
The Filament renderer now uses WallMotion3D for anchors, marble, rails, particles and camera in one world coordinate system. Stride has no fixed minimum and is capped at 2.4 world units/sec; short notes use smaller keys and a globally clearance-limited marble. Downhill side-to-side paths keep the original layout's lateral intent but no longer reproduce exact full-circle/spiral geometry in 3D. Bounce height scales with vertical drop and time; no contact hold is deducted from flight. A deterministic 0.8-second camera window follows route position, not bounce peaks. Local audio, generated notes, MIDI timestamps and Canvas fallback are unchanged. Tests sample speed and exact anchors. Dense notes can require very small keys/marble; complete mesh collision and device visual quality are not established by these tests.
