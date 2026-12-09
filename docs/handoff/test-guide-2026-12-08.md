# Test and review guide: the next build (2026-12-08)

Everything on `main` that is written but not yet seen in play. Sources: every open line on the play-check issue [#2489](https://github.com/cybersicilian/exilecraft/issues/2489) (body and 287 comments, **360 checks, none ticked yet**), the 19 commits since the last passing `buildMods` (8802877f, this morning), and the open stand-alone check issues. Generated 2026-12-08; #2489 stays the record: tick a line there when it plays right, or open a finding issue and link it on the line.

> This file is an index: it was over the 60 KB a file budget, so its text lives in the parts below (`test-guide-2026-12-08/`), in their original order, each at most 24 KB and named by its first heading. Search them with `grep -rn <word> test-guide-2026-12-08/`. Add new text to the part where its topic is (a list kept newest first starts in part 1). When a part passes 24 KB, move its tail to a new file beside it, `NNa-<first heading>.md`, and list it here.

## Contents

1. [How to run this build, in order](test-guide-2026-12-08/01-how-to-run-this-build-in-order.md)
     - [New since this morning's build (19 commits, no #2489 line yet)](test-guide-2026-12-08/01-how-to-run-this-build-in-order.md#new-since-this-mornings-build-19-commits-no-2489-line-yet)
     - [GameTests to run](test-guide-2026-12-08/01-how-to-run-this-build-in-order.md#gametests-to-run)
     - [Stand-alone check issues (open, outside #2489)](test-guide-2026-12-08/01-how-to-run-this-build-in-order.md#stand-alone-check-issues-open-outside-2489)
   - [Every open check on #2489, by area](test-guide-2026-12-08/01-how-to-run-this-build-in-order.md#every-open-check-on-2489-by-area)
     - [Command Post, defence and invasions (25)](test-guide-2026-12-08/01-how-to-run-this-build-in-order.md#command-post-defence-and-invasions-25)
2. [Bosses (31)](test-guide-2026-12-08/02-bosses-31.md)
3. [Towns, NPCs, crime and quests (61)](test-guide-2026-12-08/03-towns-npcs-crime-and-quests-61.md)
   - [Creatures and bestiary (18)](test-guide-2026-12-08/03-towns-npcs-crime-and-quests-61.md#creatures-and-bestiary-18)
4. [World, worldgen and sky (51)](test-guide-2026-12-08/04-world-worldgen-and-sky-51.md)
5. [Food, farming, fishing and alchemy (43)](test-guide-2026-12-08/05-food-farming-fishing-and-alchemy-43.md)
6. [Crafting, processing and machines (70)](test-guide-2026-12-08/06-crafting-processing-and-machines-70.md)
   - [Gear and combat (8)](test-guide-2026-12-08/06-crafting-processing-and-machines-70.md#gear-and-combat-8)
7. [Character, Ledger and UI (25)](test-guide-2026-12-08/07-character-ledger-and-ui-25.md)
   - [Compile, boot and pack (8)](test-guide-2026-12-08/07-character-ledger-and-ui-25.md#compile-boot-and-pack-8)
   - [Other (20)](test-guide-2026-12-08/07-character-ledger-and-ui-25.md#other-20)
