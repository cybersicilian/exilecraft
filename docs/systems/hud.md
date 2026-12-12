# HUD, inventory and panels

Status page for one system (Ian, 2026-12-11: one lane per system, aimed at 100%). Design lives in DESIGN-CALLS
("Exile Core HUD layout: hotbar wings", "Dusk, the crown and cards", "The look-at panel reads your skills", "Carried
instruments on the HUD", "The room card's defaults", "Implant frame slots"), [look-at-panel.md](../look-at-panel.md),
[accessories.md](../accessories.md), [houses.md](../houses.md) (the room card) and
[multiblock-look-and-panels.md](../multiblock-look-and-panels.md). Roadmap rows: `docs/progression/plan-100.csv`
(Kind=System, Item "HUD, inventory and panels").

## What the system is

Everything the player reads off the screen outside the world: the crown HUD over the hotbar (`hud/client`: wings,
gauges, badges, boss bars; a reading at rest is off the screen), Dusk panels and the one ink every mod's screens are
re-inked with, cards with nested words and automatic gear comparison, the look-at panel (Jade, reading your skills),
the room card (`house/client/RoomPanel`), carried instruments as gauge rows, and the inventory: rows opened by perks,
your own crafting ring, the accessory pool (3 growing to 6), back, ammo, shield and single-kind slots
(`inventory/`, `accessory/`, `compat/CuriosPool`).

## 100% means

| # | Outcome (checkable) | Status |
| --- | --- | --- |
| 1 | Built and landed: crown HUD, Dusk ink, cards and comparison, look-at panel, inventory screen with perk rows, own grid, pool, back/ammo/shield slots | Done in code, compiled in earlier jars |
| 2 | The room card settled: owner, facts, machines, Jade under it, placement and fold defaults (#2454) | Done in code; defaults recorded 80c2eaae. Left: Ian's look in a client (#2454) |
| 3 | The implant frame's accessory slots (#2968): two pool slots while the frame is fitted, capped at six | Landed d6c136af (2026-12-11), uncompiled; `AccessorySlotsTest.theImplantFrameGrowsThePoolButNeverPastItsMost` |
| 4 | Instruments' HUD rows for the second wave (fish finder, climate gauge, weather radio, lunar calendar, Terra Curio's five) | Antigravity lane, #2949 |
| 5 | Single-kind inventory slots from perks (ore bag, hod) | Antigravity lane, #265 |
| 6 | Readouts other systems ask of the HUD: crop band in Jade and the Ledger (#3309), what killed you on the cryopod panel (#3243) | Antigravity lane |
| 7 | Render costs from the FPS review cut (HUD, bench) | Antigravity lane, #1880 |
| 8 | Drawn art: the room card's ~27 glyphs and emblems | Next sprite batch (DESIGN-CALLS "The room card's defaults" 3) |
| 9 | Compiled and seen in play: the room card in five room kinds, the frame's pool slots (fit a frame: pool shows 5 open) | Waits on Ian's build and play check (#2454, #2968's comment) |
| 11 | Bare action-bar text gone: the six #3397 features (rings, Lunar Calendar, Read It, Musicianship, capture survey, cannon) speak through the Cue kit; action_bar.py guards them | Landed 27ef0727, call recorded 427a0a37 (2026-12-12), uncompiled |
| 10 | Docs current: this page, accessories.md, implants.md | Done 2026-12-11 |

## Percent

45% before 2026-12-11 (plan-100.csv). About 50% after the lane: both "Your call" rows are settled with recorded
defaults and the frame slots are in code. No Claude-lane rows remain; the rest is Antigravity's four rows (outcomes
4-7), art (8) and Ian's build and play (9, the last 20%).
