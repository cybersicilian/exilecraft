# GameTest first run, 2026-12-14

The first full run of each mod's GameTests after the December sweep, which wrote several hundred that had never run.
They run one mod at a time on Ian's Mac, through `python3 tools/game-slot/build.py :<mod>:runGameTestServer`, which
takes the GameTest slot and writes a log per run to `build/gametest-logs/`. No run starts while the machine is loaded.

Rules for this pass: a failing test is fixed where it is wrong (the code or the test), never skipped, disabled,
deleted or weakened. A test that cannot pass without art, a jar or a design call stays failing and is listed below
with the reason. Results meant for an issue are written here; the coordinator posts them.

Before the run: the three #3489 tests got batches of their own (`bestiary_diet_scan`, `others_beds`), so
`EXILE_GAMETEST_BATCHES=bestiary_diet_scan,others_beds` runs them alone.

| Mod | Ran | Passed | Failed | Fixed (commit) | Still failing |
|---|---|---|---|---|---|
| exile-core | | | | | |
| exile-frontier | | | | | |
| exile-commons | | | | | |
| exile-legends | | | | | |
| exile-tinkers | | | | | |
| exile-wilderness | | | | | |

## Per mod

### exile-core

Not run yet.
