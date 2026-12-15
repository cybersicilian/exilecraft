# GameTest first run: triage by reading, 2026-12-14

Per-test tables from the five reading passes (no test was run by them; the Mac reruns). The run counts and the failing list live in gametest-first-run-2026-12-14.md. Each table says the cause, which side was wrong, the fix and commit, or what a debug run should print.

> This file is an index: it was over the 60 KB a file budget, so its text lives in the parts below (`gametest-triage-2026-12-14/`), in their original order, each at most 24 KB and named by its first heading. Search them with `grep -rn <word> gametest-triage-2026-12-14/`. Add new text to the part where its topic is (a list kept newest first starts in part 1). When a part passes 24 KB, move its tail to a new file beside it, `NNa-<first heading>.md`, and list it here.

## Contents

1. [For the Mac before the rerun](gametest-triage-2026-12-14/01-for-the-mac-before-the-rerun.md)
     - [core](gametest-triage-2026-12-14/01-for-the-mac-before-the-rerun.md#core)
   - [w8-core: Exile Core GameTest failures (first run, 2026-12-14)](gametest-triage-2026-12-14/01-for-the-mac-before-the-rerun.md#w8-core-exile-core-gametest-failures-first-run-2026-12-14)
     - [frontier-a](gametest-triage-2026-12-14/01-for-the-mac-before-the-rerun.md#frontier-a)
   - [exile-frontier GameTest triage, first half (w8-frontier-a)](gametest-triage-2026-12-14/01-for-the-mac-before-the-rerun.md#exile-frontier-gametest-triage-first-half-w8-frontier-a)
     - [frontier-b](gametest-triage-2026-12-14/01-for-the-mac-before-the-rerun.md#frontier-b)
2. [w8-frontier-b: exile-frontier GameTest failures, second half](gametest-triage-2026-12-14/02-w8-frontier-b-exile-frontier-gametest-failures-second-half.md)
     - [Missing jar: Tinkers' Construct in Frontier's dev run](gametest-triage-2026-12-14/02-w8-frontier-b-exile-frontier-gametest-failures-second-half.md#missing-jar-tinkers-construct-in-frontiers-dev-run)
     - [Debug asks](gametest-triage-2026-12-14/02-w8-frontier-b-exile-frontier-gametest-failures-second-half.md#debug-asks)
     - [Notes for the rerun](gametest-triage-2026-12-14/02-w8-frontier-b-exile-frontier-gametest-failures-second-half.md#notes-for-the-rerun)
     - [legends](gametest-triage-2026-12-14/02-w8-frontier-b-exile-frontier-gametest-failures-second-half.md#legends)
   - [w8-legends triage (exile-legends 35, exile-commons 14). Nothing compiled, nothing run.](gametest-triage-2026-12-14/02-w8-frontier-b-exile-frontier-gametest-failures-second-half.md#w8-legends-triage-exile-legends-35-exile-commons-14-nothing-compiled-nothing-run)
     - [exile-legends](gametest-triage-2026-12-14/02-w8-frontier-b-exile-frontier-gametest-failures-second-half.md#exile-legends)
     - [exile-commons](gametest-triage-2026-12-14/02-w8-frontier-b-exile-frontier-gametest-failures-second-half.md#exile-commons)
     - [tinkers](gametest-triage-2026-12-14/02-w8-frontier-b-exile-frontier-gametest-failures-second-half.md#tinkers)
   - [exile-tinkers: the 28 failing GameTests of the first run (2026-12-14)](gametest-triage-2026-12-14/02-w8-frontier-b-exile-frontier-gametest-failures-second-half.md#exile-tinkers-the-28-failing-gametests-of-the-first-run-2026-12-14)
3. [Shared notes](gametest-triage-2026-12-14/03-shared-notes.md)
   - [Reading pass 6: exile-core and exile-commons (2026-12-15)](gametest-triage-2026-12-14/03-shared-notes.md#reading-pass-6-exile-core-and-exile-commons-2026-12-15)
     - [exile-core](gametest-triage-2026-12-14/03-shared-notes.md#exile-core)
     - [exile-commons](gametest-triage-2026-12-14/03-shared-notes.md#exile-commons)
   - [Reading pass 6: exile-frontier (2026-12-15)](gametest-triage-2026-12-14/03-shared-notes.md#reading-pass-6-exile-frontier-2026-12-15)
4. [Reading pass 6: exile-legends, exile-tinkers and exile-command (2026-12-15)](gametest-triage-2026-12-14/04-reading-pass-6-exile-legends-exile-tinkers-and-exile.md)
     - [exile-legends](gametest-triage-2026-12-14/04-reading-pass-6-exile-legends-exile-tinkers-and-exile.md#exile-legends)
     - [exile-tinkers](gametest-triage-2026-12-14/04-reading-pass-6-exile-legends-exile-tinkers-and-exile.md#exile-tinkers)
     - [exile-command (pass 3's 18)](gametest-triage-2026-12-14/04-reading-pass-6-exile-legends-exile-tinkers-and-exile.md#exile-command-pass-3s-18)
   - [Reading pass 7: exile-command (2026-12-15)](gametest-triage-2026-12-14/04-reading-pass-6-exile-legends-exile-tinkers-and-exile.md#reading-pass-7-exile-command-2026-12-15)
5. [Reading pass 7: exile-core, exile-commons, exile-frontier, exile-legends and exile-tinkers (2026-12-15)](gametest-triage-2026-12-14/05-reading-pass-7-exile-core-exile-commons-exile-frontier.md)
     - [exile-core](gametest-triage-2026-12-14/05-reading-pass-7-exile-core-exile-commons-exile-frontier.md#exile-core)
     - [exile-commons](gametest-triage-2026-12-14/05-reading-pass-7-exile-core-exile-commons-exile-frontier.md#exile-commons)
     - [exile-frontier](gametest-triage-2026-12-14/05-reading-pass-7-exile-core-exile-commons-exile-frontier.md#exile-frontier)
     - [exile-legends](gametest-triage-2026-12-14/05-reading-pass-7-exile-core-exile-commons-exile-frontier.md#exile-legends)
     - [exile-tinkers](gametest-triage-2026-12-14/05-reading-pass-7-exile-core-exile-commons-exile-frontier.md#exile-tinkers)
