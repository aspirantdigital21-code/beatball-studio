# Roadmap milestone 127: first continuity candidate

Base: feb9cb2ca29da45531219046433a049a7eff27d4. Music timestamps unchanged. Existing test sources preserved.

Production legacy rebound pass is active with restitution 0.15–0.98, tangential and speed checks, sampled pad, mount and prior-guide clearance. Continuous guide entry repair preserves previous launch derivative. Rail interpolation returns the derivative of its actual position. Gravity policy centralizes V2/planar acceleration; legacy wall retains its authored 2x acceleration for compatibility pending geometry migration. Authored cubic fallback is not ballistic. Planar rolling time profile is bounded for monotonicity.

Limitations: unresolved legacy contacts and guide-to-guide joints are logged, not claimed solved. Legacy unchecked fallback remains. Full wall layout GPU/device tests and every mechanism boundary/tempo combination are not established by these JVM fixtures. Pad impacts require a valid instantaneous impulse rather than C1 velocity equality. No guarantee of zero clipping in arbitrary imported layouts. CI must pass for the exact commit before advancing.

## CI #129 regression and hardening
CI #129 compiled, then failed `PlanarMachineTest.allMechanismsJoinExactScoreContactsAndStayAboveFloor` (177/178 debug tests passed). The planar gravity change exposed unbounded long hops. This corrective commit bounds flight time and retains the contact timestamp, retains the original failing test, adds explicit C0/C1 guide-joint diagnostics, compatible guide reprofiling, and three regression methods. Sharp/incompatible guide joints and unsafe authored fallbacks can still be unresolved; these are logged, not certified as continuous. CI must pass before milestone 128.

## CI #130 regression
180/181 debug tests passed; the new compatible guide joint fixture failed because the legacy ladder's absolute-sine hop has a nonzero endpoint slope. Both ladder paths now use smooth squared-sine lifts with exact centerline endpoint tangents. Added two tests for sampled derivative agreement in both directions and rung clearance in refined and fallback paths. The original 181 tests remain unchanged. The geometry of arbitrary incompatible guide joints remains explicitly unresolved; CI verification is required.
