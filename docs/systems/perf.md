# Performance

Status page for one system (Ian, 2026-12-11: one lane per system, aimed at 100%). Design and measurements live in
[performance.md](../performance.md) (graphics profiles, the perf.json tour, results, chunk generation) and
[memory-budget.md](../memory-budget.md) (the 8 GB budget and what keeps the pack inside it). Calls are in
DESIGN-CALLS § "Performance defaults" and § "The 8 GB client budget". The roadmap rows are
`docs/progression/plan-100.csv` (Kind=System, Item "Performance").

## What the system is

The pack runs at #36's budget (60 fps with shaders, 90 without, at 12 chunks, on a mid-range laptop) inside 8 GB of
heap for client and integrated server together. Players pick one graphics profile (Auto, Low to Ultra; Exile Core
`client/perf/`, rules in `libs/exile-rules/.../rules/perf/`). The pack's optimization mods (ModernFix, FerriteCore,
Lithium, Sodium, EntityCulling, ImmediatelyFast, MoreCulling, Cull Leaves) carry pinned configs. Our own code is
held to the same budget: costs found by JFR passes are fixed in the mod that owns them. Exile Lens's `perf.json` and
`memory.json` tours, `tools/perf/jfr_hot.py` and the block-state census are how it is measured.

## 100% means

| # | Outcome (checkable) | Status |
| --- | --- | --- |
| 1 | Graphics profiles: Auto detection, fps step-down, pins, Video Settings page, `/graphics` | Done in code (performance.md "Graphics profiles"); seen in game in the 30 Nov runs |
| 2 | Memory: the client and integrated server fit 8 GB, live set under 5 GB, recorded in memory-budget.md | Measured 29-30 Nov (4.1 GB fresh, played saves #1358); a rerun on current main under `-Xmx8G` waits on Ian's build (plan row "Your build") |
| 3 | FPS: perf.json with JFR on current main against the bd1bc15d baseline, table in performance.md | Waits on Ian's build (#3091) |
| 4 | Known client costs fixed: Ledger catalogue off the client thread (#3074), townsfolk/bench/HUD render costs (#1880), Every Compat precompute (#2866), Amendments wall lantern heap (#2873), DH under the act fog (#3153) | Antigravity lane (plan rows) |
| 5 | Punchy's resource reload stops parsing every model JSON (a 30 s frame on 9 Dec) | Written, uncompiled (c863b1e6): `compat/punchy/MappedModelBonesMixin` skips the scan and parses only the mapped models. Waits on Ian's build and a reload check (#3079) |
| 6 | Optimization-mod choices settled (#1397): Cull Leaves, Clumps, EntityCulling vehicle tick whitelist, Weather2 storm density | Cull Leaves settled (DESIGN-CALLS: one leaf culler). Clumps cut and 40 vehicle ids whitelisted (6ff67d7e, DESIGN-CALLS § "Optimization mods"). Weather2 density: Ian kept the default (2026-12-11, "Default density; keep the cuts"). Done; #1397 closed |
| 7 | Asset weight (#2725): shockwave particle shrunk, GeckoLib keyframe thinning in the boss pipeline, boss skin size | Shockwave 1024 to 256 (168995af). Ian ruled boss sheets at 1024 (2026-12-11): `bosses.py` caps sheets (`sheet_cap.py`) and thins baked clips (`anim_thin.py`); 32 sheets of 11 bosses halved, 56 clip files 43.5 to 20.2 MB. Hollow Star left at 2048 (its own thread). GeckoLib cache size after reload: Ian's build (#1358 histogram) |
| 8 | Docs current: performance.md, memory-budget.md, this page | Current 2026-12-11 |
| 9 | Compiled and seen in game | Waits on Ian's build |
