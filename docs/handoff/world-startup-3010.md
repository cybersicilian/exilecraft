# New-world startup (#3010)

Done means a fresh world is joinable in under 60 seconds on Ian's Mac and its complete history matches the existing pipeline. Keep the issue open until a timed fresh-world run and a same-seed history comparison establish both.

1. Build the finished changes when Ian requests a build, then run a fresh world through the game slot and capture the complete startup log. Check the new survey and history phase timings against `World prep: ready`.
2. Profile the dominant phase on that same configuration. Preserve ordered naming, the full survey and all history-dependent worldgen; compare the resulting survey and history against the baseline for the same seed and configuration.
3. Time the optimized fresh world on Ian's Mac, including time until it is joinable; repeat the comparison and keep #3010 open if either criterion fails.

The reported December 7–9 runs predate the later per-thread surface-search terrain reader (#3452). Survey regions already run in parallel. `RealmHistory.beforeSpawn` waits for the full survey, simulation and Chronicle; landmark and settlement generation can depend on history, so allowing players in before it finishes requires a separate consistency design. Existing survey caching helps retries of an owed history, not a fresh seed.

The added log splits seed-source setup from the rest of the survey sweep, and separates simulation wait, season retrieval/telling, and Chronicle/lore setup. The old sweep figure includes source setup and ordered region construction. The lore setup figure ends when background flesh work is scheduled, not when it completes. These timings diagnose future runs; they do not accelerate startup or prove the target.
