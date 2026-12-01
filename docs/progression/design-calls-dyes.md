# Design calls: dyes (2026-12-01)

Ian: "Dyeing should overlap with plants and animal drops now, and of course, we'll want some of the cooler dye systems
from Terraria and dye slots as well as rare plants for dyes etc." The system is [docs/dyes.md](../dyes.md), the
roster [dyes.json](dyes.json), umbrella [#1532](https://github.com/cybersicilian/exilecraft/issues/1532). Each call
below took the sensible default (rule 10); Ian can overturn any of them.

1. **Two layers of colour.** Plain colour stays the 16 vanilla dyes for every block and item
   (`mechanic:dye_framework`, and the cut of extra colours stands). Terraria's dyes become *wearable* dyes: a look on
   what a player wears, from a dye slot, never a colour of a thing. Why: the 16-colour framework is what lets every
   block set be logically complete (rule 3); a wearable look adds a verb (dress your character) without a 17th
   colour for every wool, glass and concrete.
2. **Every colour from plants and from animals.** Each of the 16 has a plant source (it already had, ~270 recipes) and
   an animal source (new: 15 routes), the four mixed colours by mixing. Routes work like flowers: grid 1, millstone 2;
   a source the grid already uses for something else is millstone only. Why: Ian's "overlap"; flowers set the
   pattern, so no new station or verb is needed (lean).
3. **Cochineal is the one new dyestuff** (scale insects from Blooming Nature's prickly pear). Why: real carmine, and it
   joins bug collecting to dyeing. Everything else uses an animal part already in the pack, giving several a job they
   lacked (the crocodile scute once its chestplate was cut, the hemolymph sac, the starfish).
4. **Mordants are chemistry's.** Alum makes Bright, green vitriol Deep, tannin Aged, nacre Lustre: Terraria's compound
   dyes from the pack's own salts (#985), so the chemist's bench feeds the dyer.
5. **Blends are open-ended.** Any two to four plain dyes make a gradient, held as colours on the item, in place of
   Terraria's fixed flame and rainbow dyes. Why: more looks for less data.
6. **A big catalogue of effect dyes** (48, each its own look; the checker fails on a repeat). Why: Ian chose the big
   roster for gems and brews ("for catalogues of things to find and collect, default to the big roster"). Names are
   our own, not Terraria's.
7. **Status dyes are the diegetic readout.** Terraria's hair dyes (life, depth, time, speed) become dyes whose colour
   shows the wearer's health, depth, hour, warmth or speed to everyone. Why: the pack is played multiplayer and
   prefers in-world cues to HUD.
8. **Eighteen rare dye plants, one per biome**, lean (one block each, no crop). A plant whose pack biome isn't built
   grows in stand-in biomes of the same climate until it is (rule 9). The Dyer buys them and sells their dyes (#1537).
9. **Dye slots: five, never consumed**, in a column between the preview and the vanity column, the cape's left of the
   cape. A row's dye colours the vanity item if any, else the armour. Why: Terraria's rule, and fewer clicks than
   re-dyeing each piece.
10. **Made in the grid for now.** Wearable dyes are shapeless recipes with a glass bottle (Dyeing trains on any recipe
    made with a dye). They move to the textile room's dye vat when #1188 builds it. Why: no hole while the vat waits.
11. **Shader packs get a tint.** Under Iris a dyed piece draws as a plain tint of its first colour; the animated looks
    need shaders off. Why: custom core shaders under a shader pack can draw nothing or crash; a tint is safe.
