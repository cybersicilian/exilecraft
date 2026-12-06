# Design calls: vanilla work blocks out, multiblocks upgraded (2026-12-05)

Ian, 2026-12-05: "Let's ditch the furnace and other vanilla crafting blocks altogether — from world generation, etc.
(anywhere where we'd use them in world generation, let's update the schematics to do it from multiblocks rather than
individual blocks to fit the thematicism of the modpack." Then: "implicit to all multiblocks I want you to go ahead and
allow them to be upgraded, sort of like oritech's system (actually, can we extend oritech's system comprehensively
throughout the modpack accordingly?)". His cards, the same day:

| Question | Ian's call |
| --- | --- |
| The five vanilla blocks that carry a pack verb (grindstone salvage, fletching-table arrows, anvil repair and Resonance costs, smithing-table trims, enchanting-table Apothic bridge) | **Move the verbs, cut all.** Salvage and fletching go to Exile Tinkers' assembly bench, repair and trims to the steel anvil, enchanting to the Arcana bench (which opens Apothic's screen). All 14 vanilla work blocks are cut: crafting table, furnace, blast furnace, smoker, brewing stand, crafter, smithing table, anvil (chipped and damaged too), stonecutter, loom, cartography table, fletching table, grindstone, enchanting table |
| How upgrades spread over the acts (Oritech's addons are Act 7) | **Per-act grades.** Each addon kind comes in grades by act, with Oritech's own blocks as the Act 7 grade. This overrides rule 2 ("verbs, not numbers") and the material-roles rule for upgrades only, by Ian's word |
| Which multiblocks take upgrades | **All of them**: Exile Core patterns and the formed machines (#2298), the built kiln and bloomery, workshops and station ladders, Immersive Engineering's kept machines, Create and IE's others. And: "take oritechs multiblock system and see if we can principly apply it across all of these systems" |
| A structure's multiblock station that doesn't fit the building | **"Rework the structure altogether"**: the building is changed to fit the multiblock, not shrunk back to a single block |

Confirmed by card later the same day: **armour trims stay on the assembly bench** (built, `TrimPlans`); only repair
goes to the steel anvil. This replaces "repair and trims to the steel anvil" in the first row.

What this reverses: `docs/multiblocks.md` (2026-12-05, earlier the same day) had cut "range, speed and efficiency
addons; Mekanism factory tiers; upgrades" as stat tiers. Upgrades are back, pack-wide, on Oritech's model.

Plan, structure analysis and issues: [docs/plans/multiblock-upgrades.md](../plans/multiblock-upgrades.md).
