# System: skills, perks and the Artificer's Ledger

Lane doc for the 2026-12-11 "every system to 100%" push. Plan rows: `docs/progression/plan-100.csv`, Kind=System,
Item "Skills, perks and the Artificer's Ledger" (58% when the push began).

## What the system is

- **Skills** (exile-core `skills/`, rules in `libs/exile-rules`): RuneScape-style XP on the 1-999 scale, multiplied by
  meals and homes, across the fight, make and odd areas. Skill tables are data:
  `mods/exile-core/src/main/resources/data/exile_core/exile/skills/<skill>.json`.
- **Perks and feats**: each skill has a branching perk ladder. A perk is live when code or data acts on its id; the
  rest wait in `exile/perk_status/deferred.json` with a reason and an issue, and their tooltip says so. The tally is
  generated: `python3 tools/skills/check_perks.py --write` writes [perk-tally.md](../skills/perk-tally.md). New perk
  classes register in `skills/PerkHooks.java`.
- **The Artificer's Ledger** (exile-core `ledger/`, key J): the diegetic book holding the Skills and Body pages,
  places, history, the chart, recipes, settings, advancements and the Atlas.

Not this lane: the progression ledger CSVs (docs/progression/ledger, the Progression lane), Annal, bosses, townsfolk
talk (#3290), the Atlas drawing module (#3207, Antigravity).

## 100% means

| # | Outcome | Status |
|---|---------|--------|
| 1 | Every perk acts, or waits with its own reason and issue; check_perks.py passes | 712 of 1194 live (59%). Wave 9 (#1837, closed): Rubber Soles, Read It, Equalise and Slide landed; the other 11 wave 9 perks wait with their own reasons in deferred.json. Make-skill verbs #1819 and odd-jobs #1821/#1818 are Antigravity's rows |
| 2 | The perk count is frozen until the live share passes 80% (#2232's ~800 extra perks) | Ian's call, row #2232. DESIGN-CALLS has no lean; left for Ian |
| 3 | Ledger Skills page, superskills, search and Back seen at GUI scales 2-4 | Ian's build/play (#2489) |
| 4 | Perk verb batches 1-2 and the Ledger Advancements page compiled and opened in a client | Ian's build (#1819) |
| 5 | Cold Ledger catalogue and recipe lookup off the client thread | Antigravity's row (#3074) |
| 6 | Ledger outputs regenerated for the 12-08/09 mods on a full index | Antigravity's row (#3070) |
| 7 | Near-repeat and muddy 16 px perk icons redrawn | Art, after Dec 15 (#2384) |
| 8 | Design calls for perks whose base rule makes them moot are settled | #3371 settled (uncompiled): `improvised_armour.spare_parts` shakes salvage loose on hits to junk armour, `improvised_armour.dented` stores hits on junk armour to slam into your next melee strike, and `vampire.shroud` weakens instead of burning even bare-headed; Jumping's Ledge Vault & Wall Kick have verbs of their own in `MovePerks` (#3334, uncompiled): straight over a ledge's lip with no hang, and one kick straight up a wall at the top of a jump; Agility keeps ParCool's vault and wall jump |
| 9 | Docs current: perk-tally.md, this file | Kept current by this lane |

The last 20% of every coded outcome is Ian's build: compiled and seen in a game. All code in this lane is uncompiled.
