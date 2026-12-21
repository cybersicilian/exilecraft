# Lab adapted-line replay (#3257)

Commit `9185cf632` counts lab insertions, replays into research with an engine-input requirement, and removes the edge with the consumer. The existing unit test covers exhaustion, a no-input lab, and removal. The Create GameTest uses a press and hoppers with simulated unloading, not the requested sequenced-assembly kit line or an actual chunk unload.

On 2026-12-20, game-slot process inspection failed in the restricted sandbox; no game or tests were launched. Complete the requested kit-line and unload GameTest and run it with `-PwithCreate` through the game slot. Keep #3257 open until verified.
