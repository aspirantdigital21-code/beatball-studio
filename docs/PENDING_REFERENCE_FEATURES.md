# BeatBall — pending reference-video features (Build 105 baseline)

Status: **NOT IMPLEMENTED — temporary development notes only.** Recorded at user's request after reviewing reference 89239.mp4. Do not start a build or change working code until explicitly instructed.

## Scope and priorities

Preserve all existing 60 path families, four generation modes (Preset, Procedural, Hybrid, Music Generated), Wall / Planar, Original and Physics V2, Music First, manual zoom, music sources and export. Add optional features as isolated layers, default OFF. Single Ball must retain existing behavior.

### P1 — primary reference features
- Multi-ball: Single (existing), Dual Independent, Mirror Sync, Alternate Sync, Melody & Rhythm, scalable 3–8 balls subject to performance and clearance. Independent trajectories, material/color and contact schedules, one unchanged master music clock.
- Symmetrical course modifiers: Mirror, Parallel, Radial, Interleaved, Opposite, Synchronized, compatible with all 60 families / four generation modes where geometry allows. Reject unsafe intersections; use independent lanes or physically feasible transfers.
- Multi-ball musical director: assign melody, bass, percussion and alternating notes; preserve original audio timing and silence, no artificial contacts claimed as music notes.
- Musical tube pad family: hollow/solid cylinders, varying heights/diameters/materials, piano/marimba/bell/chime mapping, optional localized vibration and glow at real contact. Symmetric, fan, grid, radial arrays. Add to existing presets, never replace them.
- Sequential localized lighting: Upcoming (dark), Contact (flash), Afterglow (decay), Completed (neutral). Link to actual physical contact and scored cues; avoid unnecessary flashing during silence.

### P2 — optional mechanisms and presentation
- Hand Clapper, Double Clapper, Flower Rotor, Spinning Fan, Counter-Rotating Paddle, Finger Flipper, Spring Hand. Shared moving contact geometry, physically feasible release, swept clearance; no decorative mechanism claimed as physical.
- Stereo contact audio: optional positional foley, left/right panning according to ball position; preserve source music and avoid clipping.
- Group Follow Camera: smooth framing of all active balls, fixed view-angle option, keep existing manual zoom. No forced automatic zoom or excessive rotation.
### P3
- Soft contact shadows, localized tube glow and visual refinements; performance-aware quality.

## Validation gates
- Existing single-ball regression tests and existing path families/modes remain intact.
- Test both geometries, exact musical contact timestamps, quiet holds, inter-ball separation/collision, moving hardware clearance, no position jumps, deterministic seeded layouts, shared preview/export motion and audio timeline.
- Device performance and actual exported video verification; no claims of complete support before tests.
- Keep current Build 105 APK and branch untouched until implementation is explicitly requested. If geometry cannot safely support a requested combination, explain it rather than silently substituting.
- Previous analysis describes two colored balls, mirrored tube arrangements, hand-like rotating paddles and rhythmic attacks around 0.25/0.50 s. These are visual/audio observations and proposals, not proof of reference internal physics or lighting algorithms.

## Deferred
This is a reference-feature backlog, not authorization to implement now. Other known existing project limitations remain separate and unresolved.
