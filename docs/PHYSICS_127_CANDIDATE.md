# Roadmap milestone 127: first continuity candidate

Base: feb9cb2ca29da45531219046433a049a7eff27d4. Music timestamps unchanged. Existing test sources preserved.

Production legacy rebound pass is active with restitution 0.15–0.98, tangential and speed checks, sampled pad, mount and prior-guide clearance. Continuous guide entry repair preserves previous launch derivative. Rail interpolation returns the derivative of its actual position. Gravity policy centralizes V2/planar acceleration; legacy wall retains its authored 2x acceleration for compatibility pending geometry migration. Authored cubic fallback is not ballistic. Planar rolling time profile is bounded for monotonicity.

Limitations: unresolved legacy contacts and guide-to-guide joints are logged, not claimed solved. Legacy unchecked fallback remains. Full wall layout GPU/device tests and every mechanism boundary/tempo combination are not established by these JVM fixtures. Pad impacts require a valid instantaneous impulse rather than C1 velocity equality. No guarantee of zero clipping in arbitrary imported layouts. CI must pass for the exact commit before advancing.
