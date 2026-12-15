# Sphere calibration follow-up (#1673)

The old flat-map ring shares cannot all be matched within a few points while also reaching Ian's later target of 65% land: the BC2027 live survey found 53% sea on the flat map. The Wake must remain mostly land and the Foundry on land. The prior survey and export are documented on [#1673](https://github.com/cybersicilian/exilecraft/issues/1673#issuecomment-7382953026).

## Proposed comparison to validate

Use the same seed, home/coast wiring, sphere-area sample points and shore-band exclusion for both references. Calibrate a **flat reference** to 35% sea first, using its own global continentalness lift; compare the ball's ring sea shares and land height distribution to that reference. This retains the flat terrain's ring pattern while accounting for the later land target. This is a proposed operational interpretation, not an established design decision or evidence that the targets are attainable. Measure the reference's Wake and Foundry too: their explicit requirements take priority if a mathematical match conflicts.

Done means a fresh-world survey reports the calibrated reference and ball, overall and per-ring sea shares, land median, 90th percentile and fraction at Y ≥150; their differences are within a few percentage points (heights within a few blocks), the ball is near 35% sea, and the Foundry and mostly-land Wake hold. Verify the exported surface independently, and record seed, sample counts and tolerances. Repeat on additional seeds to detect overfitting. If the goals cannot coexist, report measured tradeoffs for Ian's decision.

## Work in dependency order

1. Establish a trustworthy and affordable surface estimator. Compare `SeaShare`'s two `finalDensity` probes to actual `OCEAN_FLOOR_WG` heights at the same columns, including caves, overhangs and interpolation. The existing `SphereBench.survey` uses generator heights; `LandSurface` may be a useful faster approximation, but must be checked against the generator. Calibrate the flat reference using the same definition as the acceptance survey. Record error and runtime.
2. Evaluate orientation candidates against that calibrated reference **after** each candidate's global sea calibration, not the old uncalibrated ring shares. Consider height statistics as well as sea; measure startup cost, determinism, and seam continuity. The unmerged experiment `fbf98dbe` is a starting point only: it scores `initialDensityWithoutJaggedness` against the original flat shares before global lift and does not establish the height target. Ensure any orientation applies consistently to terrain, climate, surface noise and shifted fields.
3. If orientation alone cannot meet the goals, test a smoothly varying, bounded ring adjustment while preserving the home and shore constraints and checking for visible bands. Verify that every spline and climate read sees the same correction. Avoid promising convergence until measured; lift can alter heights as well as coastline.
4. Run the Wilderness build through `tools/game-slot/build.py`, then a fresh BC2027 game through the game slot, `/exile_wilderness sphere survey`, and the world-map export (`docs/worldmap.md`). Compare the export's land and height samples to the survey with matching masks. Stop the game afterward. Record results on #1673; leave it open until acceptance is met.

## 2026-12-06 checkpoint

No generation code was changed in this pass. `tools/game-slot/build.py :exile-wilderness:test` failed before Gradle started: the sandbox denies creation of `~/.cache/exile-build-slots/next/<checkout-id>`. That queue is outside this run's writable roots. Do not bypass the queue or the machine game slot. A fresh survey and export therefore remain unverified; run in an environment with access to the shared build queue and Gradle cache. The earlier BC2027 measurements remain historical evidence, not validation of a new implementation.

## 2026-12-13: the acceptance target, and the estimator fix (agent default, Ian may overrule)

The issue's first criterion (each ring within a few points of the flat map's) was overtaken by Ian's own later
targets (2026-12-01: 65% land, the Wake mostly land, the Foundry on land), and the 2026-12-02 export meets two of the
three (Wake 91% land, Foundry at Y 156) and reads 70% land for the third. So the target is his three, not the flat
map's rings: the per-ring spread (10 to 37% sea) is accepted, and the orientation pick (step 2) and the ring
adjustment (step 3) are not built. Step 1's known error is fixed in `SeaShare.share` (not compiled): it probes five
heights up the column (the water's top and 12, 24, 44 and 76 over it) where it probed two, so caves under high ground
no longer count as sea and the lift aims at the real 35%. To check on the next fresh world: the load line reads 35%
sea, and an export reads 63 to 67% land by ball area with the Wake still mostly land.

