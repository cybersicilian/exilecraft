# Design calls: metal singularities and the Starseed ([#1114](https://github.com/cybersicilian/exilecraft/issues/1114))

Kept apart from [DESIGN-CALLS.md](DESIGN-CALLS.md), which is over the 60 KB file budget.

Ian, 2026-11-30, exploring Avaritia: the mod stays out, and one idea from it comes in. **A pure feed of one metal
condenses into that metal's singularity, and every singularity together builds the capstone.** Avaritia's other pieces
are already in the pack or break the rules:

| Avaritia | Why not |
| --- | --- |
| Extreme Crafting Table (9×9) | The grand assembly table's ring 6 is the large grid (rule 1) |
| Neutronium Compressor | AE2's Matter Condenser already eats items into a singularity, Act 8 (rule 1) |
| Neutron Collector | Free matter from a box, with only bigger numbers (rule 2) |
| Infinity and Skullfire gear | No vanilla-style gear (rule 6); it would undercut Act 10 and the Hollow Star |
| Crystal Matrix, Neutronium, Infinity ingots | Materials with no role of their own (rule 11) |

Mystical Agradditions' neutronium crop stays hidden.

## Ian's calls (2026-11-30)

1. **The capstone opens the Recurrence.** The Starseed, built from every singularity, is loaded into the Stellar Cannon
   to start Afterlight's boss rush (`docs/leads-plot.md`, lead `recurrence`). The ending itself (four keys, the Dark
   Realm, the Hollow Star) never asks for it. It is post-game, the place Avaritia's grind sits.
2. **Every pack metal gets a singularity**, not one per act and not four per Reach. Options were: one per act, Acts 0-9
   (ten); four, one per Reach theme; every metal (chosen).

## Calls with defaults (rule 10; Ian can overrule)

3. **Which metals.** Every material with an ingot tag (`#c:ingots/<m>`) that also has a Mystical Agriculture resource
   crop in the pack (MA's own metal crops plus Exile Core's `CROPS` table, `families/nature.md` "The pack's own
   crops"). The rule makes the list renewable by construction: a metal you can only get from a boss, from loot or in
   Act 10 can't be condensed by the thousand, so none of those is asked for. The list is generated, never typed out.
   About 40 metals today, from copper to prometheum. A metal that gains a crop (#1010: starsteel, verdigris, enderite)
   joins the set automatically.
   - Options: (a) this rule (default); (b) every `#c:ingots/*` in the pack, including boss drops and the Reach metals,
     which would make the Recurrence depend on boss farming and make Act 10's materials effectively infinite (the
     reason Agradditions has no Act 10 grade, DESIGN-CALLS § nature).
4. **The mechanism is AE2's Matter Condenser, fed pure.** No new machine. The condenser's singularity mode works as
   today for mixed input (`ae2:singularity`, the quantum bridge's ingredient, unchanged). While every item fed since
   the last output belongs to one metal (its ingot, nugget or storage block tag), the condenser counts that metal.
   Reaching the threshold produces that metal's singularity instead. One stray item makes the batch mixed and it ends
   in a plain AE2 singularity. The verb is a dedicated, filtered feed: a factory that can isolate one metal at volume.
   - Hook: a mixin on `appeng.blockentity.misc.CondenserBlockEntity` in `mixin/compat/ae2/`, named by string and loaded
     only with AE2, the same as `InscriberCleanRoomMixin`. The batch's metal is stored in the block entity's saved data.
5. **One item, many metals.** `exile_core:singularity` carries its metal as a data component (`exile_core:material`),
   tinted from the metal's colour, named "<Metal> Singularity". It is one registry entry, not 40. EMI shows one stack
   per metal and one condenser recipe each.
6. **Threshold: 4,096 ingots' worth** (ingot 1, nugget 1/9, block 9) for every metal. One number, no per-metal
   scaling: the rarer metals are already slower to grow. AE2's plain singularity stays at its own 256,000.
7. **When.** A singularity can be made from Act 8, when the condenser opens, so a group can bank them through Acts 8-10
   (rule 12: no valley; the grind spreads over three acts). Insanium metals (Act 9) come last on their own.
8. **The Starseed is built in the world, not in a grid (rule 4).** A Starseed Cradle block (Act 10, grand assembly
   table, Engineering 75) takes singularities one at a time by right-click, one per metal, and refuses duplicates and
   anything else. It brightens as it fills, and its tooltip and Jade line list the metals still missing. This makes it
   the group's shared tally and trophy on the base floor. When every metal is in, the cradle closes, and breaking it
   drops the finished Starseed (`exile_core:starseed`). Breaking an unfinished cradle drops the cradle with its
   contents kept, like a shulker box.
   - Options: (a) the cradle (default); (b) one grand assembly recipe, which would need a grid of ~40 inputs that ring 6
     doesn't have, and is a menu.
9. **Loading and spending.** After the Archon falls (lead `archon`), the Stellar Cannon takes the Starseed in the
   slot that held the four keys. Firing it starts the Recurrence. A failed run hands the Starseed back. A finished run
   spends it, so a second Recurrence takes a second full set.
   - Options: (a) spent on a win (default); (b) never spent: one set unlocks the Recurrence for good.
   - **Applied (2026-12-13, #1114, not compiled):** (a). Exile Frontier `boss/Recurrence.loadStarseed`, reached
     from `boss/cannon/CannonChargers.use`: a Starseed used on a woken, empty charger on the crown is taken once the
     world flag `boss/archon` is set, and the run starts. Setting it in the charger is the firing: the gun is not
     shot again. The run is fought on the Kneeling Ring at the Cannon's foot, due east of the bore, since the crown
     is a ring round the open bore (agent default); the first shape gathers after 20 seconds, time to come down. A
     run lost, abandoned or stopped drops the Starseed back at the arena. The Cannon is Exile Frontier's, so no
     CelesTech fork change was needed.
10. **Names.** "<Metal> Singularity" (no clash: AE2's is plain "Singularity", CelesTech's is "Singularity Cell").
    "Starseed": matter condensed until it could become a star, the player's own answer to the Hollow Star.
11. **What a singularity does.** One thing: it goes into the cradle. No tool modifier, no seed of infinite metal (the
    resource crops already do that, rule 1), no display block of its own (the cradle is the display).

## What changes where

- `mods/exile-core`: the condenser mixin, the singularity item and component, the cradle block and Starseed item, EMI
  recipes; Stellar Cannon load slot (CelesTech fork, beside the four keys).
- Generator: the metal list from MA's crop registry and `CROPS`, filtered by `#c:ingots/*`; tints from the material
  colours.
- Ledger and matrix: rows for `exile_core:singularity`, `exile_core:starseed_cradle`, `exile_core:starseed`;
  `ae2:singularity` keeps its row.
- `docs/leads-plot.md`: the `recurrence` lead's steps begin with loading the Starseed.
- The Recurrence's own content (its bosses, rewards and rules) is the boss thread's, not this call's.
