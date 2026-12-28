# Block registration rules

Every Compat checks whether another mod already supplies each proposed block. Its two registration methods bind Java regular expressions to the wood or leaf ID and the entry name. The bundled wood and entry lists contain 15 and 80 plain names respectively. The leaf filter includes five regular expressions.

**Block registration rules** (`entryRules`) is enabled by Auto in Standard and Compact for Every Compat 1.21-2.11.62. Off skips both hooks. Set `-Dexilecraft.optimize.entryRules=false` on a manually managed profile for the same fallback. The dedicated server keeps its original behavior.

`LiteralRules` compares only names made of ASCII letters, digits, slash, underscore, colon and hyphen with exact string equality. Every other expression uses the original regex behavior, including dots, escapes and invalid expressions. The block filter list and the block-name substring fallback remain unchanged. Short-circuit order stays intact. The implementation stores no names, patterns or decisions between calls.

## Offline validation

Run `~/.local/bin/agent-check -- tools/perf/check-entry-rules.sh "$GAME"` with Java 21, Python 3.11+, the pinned local mods, NeoForge dependencies and the matching instance directory as GAME. The test checks the pack SHA-512, the actual method references and their captured String slots, and exercises the original and transformed class files. Only the external config, registry and mod presence APIs use stand-ins. Inputs include the packaged config and synthetic variations with alternate lists, invalid patterns and short-circuit cases. All 988 predicate and exception cases and 9,600 registration cases agreed across the three modes.

The Java 21 replay on this Mac used 2,500 synthetic registrations per pass, one processor, a 192 MiB heap and three passes per mode in alternating order. These medians come from thread allocation counters and a monotonic clock.

| Code path | Allocated bytes | Bytes per check | Elapsed ms |
|---|---:|---:|---:|
| Original | 358,401,656 | 143,361 | 740.1 |
| Type and entry filters | 51,647,288 | 20,659 | 162.7 |
| Filters and built-in rules | 10,766,544 | 4,307 | 93.9 |

Both hooks together reduced temporary allocation by 97.0% on this input. Timings depend on warm-up and machine load. The comparison overlapped other startup work on the Mac. Use the allocation counts when evaluating this change. The original lead came from 31 sampled allocation stacks in the .7 startup recording. Neither that sample weight nor these allocated bytes measure retained heap or process memory.

For [#3709](https://github.com/cybersicilian/exilecraft/issues/3709), verify first launch, registry agreement on server join and modded wood and leaf variants after reload with the [play recorder](play-measurements.md). Compare the same build and profile with this option enabled and disabled.
