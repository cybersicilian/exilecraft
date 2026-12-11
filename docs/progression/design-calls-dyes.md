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

## Paint (Ian, 2026-12-01: "Can we also extend this to paint as well?")

12. **Paint is Terraria's, held to the every-mod rule.** Ian's rule from the frameworks audit stands: "if you're going
    to support painting, it should be supported by every mod consistently". So paint tints any placed block of any mod,
    and it is built only once a spike ([#1554](https://github.com/cybersicilian/exilecraft/issues/1554)) shows that
    every way a block is drawn can take the tint (the vanilla and Sodium meshers, block entity renderers, Create's
    Flywheel parts). If one path can't, Ian decides between paint on every block but those and no paint.
    `mechanic:in_world_painting` moves from cut to hook; the partial systems stay off.
13. **Sixteen colours, as a tint.** Paint uses the 16 plain colours only (no colour beyond the 16 comes back), drawn
    over the block's texture. It does not replace the crafted dyed variants: wool, concrete and glass keep theirs, and
    paint covers what has no dyed form. Why: rule 3 keeps every 16-colour set whole, and a tint adds a verb (colour a
    build in place) without a 17th colour.
14. **Two coats, no paint effects.** Glow Coat (Terraria's illuminant: full bright, no light) and Ghost Coat (Terraria's
    echo: hidden unless you hold a wrench or wear goggles, the facade rule) each add a verb. Terraria's shadow and
    negative paints are only colours or need a terrain shader, and animated looks on terrain would cost every chunk
    mesh, so they stay on what you wear (lean).
15. **Binders from both kingdoms.** An egg (tempera), honeycomb (beeswax) or the kitchen's plant oil binds a paint, so
    paint joins the plant and animal overlap with no new item.
16. **One pot is brush, roller and sprayer.** Use paints a block, sneak-use paints the nine in the clicked face, a pot
    in the off hand paints what you place, and soap scrapes it off. Why: fewer clicks, and three tools would be three
    items for one verb. Breaking a block loses its paint (it drops plain).
17. **Paint passes the every-block test, so it is built.** The spike ([#1554](https://github.com/cybersicilian/exilecraft/issues/1554))
    tinted, lit and hid placed blocks in all four draw paths (vanilla mesher, Sodium, block entity renderers, Flywheel
    instances), hooking where quads are written, so no mod's own model is replaced. What stays plain is not a placed
    block: blocks while they move (the build carries paint through pistons, contraptions and falling, #1555), parts a
    block entity draws outside its buffer, overlays and wire spans. Flywheel's path was compiled and read, not run (this
    Mac's OpenGL 4.1 has no Flywheel backend).

## Mordants on blocks (#985, 2026-12-09 sweep, default calls)

18. **On blocks a mordant shifts within the 16.** Alum lifts (red to pink), green vitriol saddens (yellow to green,
    brown to black), tannin browns (red to brown), on a placed block of a 16-colour family, one mordant per block. Why:
    call 13 keeps blocks to the 16, so a mordant's verb there is the shift, not a new shade; the shifts follow the real
    chemistry (weld and iron make olive, tannin and iron make ink). Nacre has no block shift (its sheen is drawn).
19. **Unmordanted cloth does not fade.** Fading would decay every wool build in a pack played multiplayer, and makes
    the mordant a tax rather than a verb. Ian may reverse this; it would want a per-block mark the chunk keeps, as paint
    does.
20. **The loom and the dye vat take no mordant step (2026-12-11, agent default).** The loom is Chipped's loom table
    (one input, pick a variant), and the textile room's vat dyes through the hand's use of a good on Amendments' dye
    cauldron (DESIGN-CALLS.md § Textile hub). A mordant acts on what comes out: used on the placed cloth (call 18) or
    bottled into a wearable dye (call 4). A mordant in the vat would only lighten or darken its colour, which mixing
    dyes in the cauldron already does, so it would duplicate vanilla-style dye mixing (#985's own limit). Reopen if a
    woven good gets a colour of its own that the 16 cannot hold.
