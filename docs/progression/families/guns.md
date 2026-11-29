# Guns family (irons_artifice, cgs, ntgl)

Design: [docs/guns-and-brewing.md](../../guns-and-brewing.md). Rows: `ledger/guns.csv`, written with the data pack
files by `tools/progression/generators/guns/guns_gen.py IRONS_JAR CGS_JAR NTGL_JAR` (it owns
`datapacks/exile-progression/data/{irons_artifice,cgs,ntgl}/` and NTGL's `data/minecraft/recipe/pistol10mm.json`).

- **Guns** have no crafting recipe: each is an Exile Tinkers gun plan (`data/exile_tinkers/exile_tinkers/gun_plans/`),
  a barrel, lock and stock plus fittings laid on the assembly bench and hammered home. The fittings carry the act
  (flint, lead, Iron's components, Create's precision mechanism, steel, cobalt).
- **Iron's Arms**: black powder is `minecraft:gunpowder` everywhere (recipes, mob loot; a stray one converts);
  components and the lead and steel cores take act metals (brass 1, lead 2, bronze 3, steel 4); bullets are copper
  then lead. Hats cut (gear rule). Emeralds in its mobs' loot drop as copper coins.
- **Create: Gunsmithing**: the flintlock, revolver, shotgun, pneumatic hammer and axe are cut with everything only they
  used; its lead, steel, sulfur and niter merge into the pack's (`#c:` tags it already ships, Almost Unified), its
  ores' biome modifiers are `neoforge:none`, and every weapon config sets `modules.attachmentScreen` false.
- **NTGL** is CGS's runtime: its own items and example guns are cut.

Open: `check_holes.py` and `check_merges.py` need the content index (`index_jars.py` on the Mac pack-run), which
this branch was not checked against; the illificer's place in raids and Legends' invasions; hat verbs as Tinkers
armor modifiers.
