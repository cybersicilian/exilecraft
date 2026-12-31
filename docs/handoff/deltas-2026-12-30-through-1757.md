# Exilecraft Handoffs Through 17:57 MST · December 30, 2026

- **2026-12-30 17:57 MST** · codex-mcp-client · `h-692236` — Portable Item Filters landed on local main 9ede01be24 (#3851). **Next:** Run python3 -B tools/tests/test_portable_filters.py and the three #3851 GameTests on the combined build. **Issues:** opened #3851.
- **2026-12-30 17:50 MST** · codex-mcp-client · `h-968c50` — AE2 expanded crafting landed on local main 216cce2d62 for #3838 P01. **Next:** Use the combined #3838 run for expandedPatternsReachTheAssembler, single and batch terminal encoding, and a formed ExtendedAE Matrix job.
- **2026-12-30 17:19 MST** · codex-mcp-client · `h-6be9ef` — Spellbuilding #3850 landed in d63d423813 and 5a42827bea. **Next:** For #3838 pair Core and exile-rules with matching Tinkers, Progression and the seven indexed Ars configs. **Issues:** opened #3850; closed #3850.


## Morning Handoffs

- **2026-12-30 12:11 MST** · me · `ej/20261230-120633-af899c` at `626e8a7`, no commits · `h-ffe168` — #3832: verified the four existing tofu recipe overrides against the pinned jar and added a six-route effective-data test. **Next:** Run the combined #3751/#3798 reload on the coordinated build; inspect logs for malformed Tofabbit recipes and exercise all six cooking routes. **Decided:** Preserve the upstream campfire, smelting and smoking routes and their timing; leave the two valid Tofacon furnace recipes in the pinned jar.
- **2026-12-30 11:03 MST** · codex-mcp-client · `main` at `c3c4826`, no commits · `h-e7633b` — Ritual Cairn chalices #3789. Reworked four in-world cups and pulse, added matching full and empty pixel sprites. Verified offline previews, 17 altar tests, generator checks, static analysis of three Java files. No build. **Next:** Check all four chalices, stem pulse during pipe fill and liquid height after bottle withdrawals on next coordinated #3789 play run. **Decided:** Use the same sprites at integer scales in the book. Keep the existing pipe sockets and public storage states.
- **2026-12-30 10:41 MST** · codex-mcp-client · `main` `ef1c190`→`1f3b477` (20 commits) · `h-7eb4b1` — #3838 .10 intake. Landed fc06a07c7 Chalk Sign and 1c9c2c2ce Light Fingers. Verified all 22 submitted rows resolved in b7a407d69. At 1f3b47794, 214 of 442 source reviews resolved. House 85a280282 passed two local upgrade and rejection tests. #3751 client 96 passed locally, 42 partial. **Next:** Reconcile the remaining #3749 reviews with both active editors. Reuse the #3751 copied-stock reopen and nine individual omissions, verify #134 death and #161 sigil retests. Run night10/audit.py and check_cut.py. Pair Common, Core, Legends, supervisor and finance delivery. Keep #3838 unpinned. **Decided:** Keep hosted writes disabled. Source-only, no build, launches, adoption or release. Review tracker o-96af530bc47f.
- **2026-12-30 10:35 MST** · codex-mcp-client · `h-abd200` — Ritual Cairn #3712 #3789. **Next:** At the next coordinated play check under #3789 inspect all six leaves, set Bloom and Forked Sky, verify the personal offhand debit and that existing well stacks stay put.
- _Older hand-offs, a line each; `ej handoff log` has them whole:_
- **2026-12-30 10:34 MST** · codex-mcp-client · `h-da3f81` — #3834 #3823 #3838 .10 House. **Next:** Intake #3838 must use the updated supervisor before staging five packs.
- **2026-12-30 10:09 MST** · codex-mcp-client · `h-acccad` — #3709 FramedBlocks trial saved 14.89 MiB in the .9 census replay but doubled cache read time. **Next:** Keep direct reads in the next layout.
- **2026-12-30 09:01 MST** · codex-mcp-client · `h-1352e8` — #3709 Checked the Alex’s Mobs pickaxe handler on 958,911 keys. **Next:** Verify real keys, pack overrides, rendering, GC, frame times and process memory via #3750.
- **2026-12-30 08:59 MST** · codex-mcp-client · `h-989170` — #3838 #3751 3b54819cd moves two conditional Sift overrides to exile-world and corrects one positive recipe assertion. **Next:** Retest StaticTreesGameTest and RecipeRulesGameTest with matching packaged data once authorized.
- **2026-12-30 08:45 MST** · codex-mcp-client · `h-5aa9c6` — #3838 #3751 613a15d4b8 adds optional Ars Additions and Goety structure targets. **Next:** Check maps, loot and copied saves in paired play.
- **2026-12-30 08:41 MST** · codex-mcp-client · `h-055763` — #3709 Checked 159,384 model files and one-pass lookup across two supplier mixes. **Next:** Measure actual cache misses, reload, physical memory and frame times via #3750.
- **2026-12-30 08:20 MST** · codex-mcp-client · `h-fa461a` — #3709 Tested two lossless sprite layouts across seven address accessors. **Next:** Check live model reads and raw pointer lifetimes via #3750.
- **2026-12-30 07:38 MST** · codex-mcp-client · `h-ceb6f4` — Starfall Wiki #3841 live at 71dad888d2. **Next:** Complete for #3838. **Issues:** opened #3841; closed #3841.
- **2026-12-30 07:32 MST** · codex-mcp-client · `h-c3ce8a` — #3709 Replayed 7,210 Mixin sources and bounded .9 state savings. **Next:** Check source reads, state occupancy, frame times and physical RAM via #3750.
- **2026-12-30 07:09 MST** · codex-mcp-client · `h-a4d47b` — #3709 Checked generated sprites. **Next:** Verify source IDs, uploads and frames via #3750.
- **2026-12-30 00:16 MST** · codex-mcp-client · `h-1f886d` — #3709 Replayed cutout sharing and checked .9 state counts. **Next:** Measure frames and RAM via #3750.

## Earlier Handoffs

[00:00–08:20 MST](deltas-2026-12-30-through-0820.md) · [23:36–23:52 MST](deltas-2026-12-29-through-2352.md) · [21:10–21:48 MST](deltas-2026-12-29-through-2148.md) · [Earlier handoffs](decisions-and-deltas-2026-12-29-am.md#deltas)

[Late afternoon, 2026-12-29](deltas-2026-12-29-late-afternoon.md)
