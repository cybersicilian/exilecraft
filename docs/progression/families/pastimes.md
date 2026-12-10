# Pastimes family (exposure, immersive_melodies)

Mods: Exposure 1.9.21 (cameras, film, developing, prints) and Immersive Melodies 0.8.5 (playable instruments).
Ledger: `ledger/pastimes.csv` (39 rows; every id of both namespaces covered: 50 Exposure ids, 22 Immersive
Melodies ids). Weave pass 2026-11-29.

## What was checked

Every item, block, recipe (Exposure 21 including its four Create sequenced assemblies, Immersive Melodies 11), loot
table and tag of both jars in the content index, and both mods' config specs (read from the jar: Exposure's
`Config$Server`, Immersive Melodies' `Config`), against README rules 1 to 11, material-roles.md, combat-classes.md
("Summoning and Bard"), skills-30.md (Performance), #459 (survey photos), #520 (the atlas) and #576 (the Bard's
instruments). Why each was added: Exposure for survey photos and builder commissions (#459, ROSTER.md); Immersive
Melodies for the Bard (Ian, 2026-11-29, #576).

## Exposure: photography as survey and chemistry

| Act | What opens | Materials |
| --- | --- | --- |
| 0 | Old photographs in chest loot (villages, mineshafts, dungeons, shipwrecks, strongholds); albums, frames, ageing | loot; book, item frame |
| 1 | Lightroom (prints), camera stand | planks, iron trapdoor, red glass safelight |
| 2 | Camera; black-and-white film; developing with water and salt; chromatic (tri-colour) prints; spyglass lens | brass body, glass lens, silver mirror; silver emulsion |
| 3 | Colour film and both high-sensitivity films; colour developing with potash lye; the light-bulb flash | lapis, prismarine, potassium hydroxide, CA light bulb |
| 4 | Interplanar projector | eye of ender, tinted glass |

- **Camera**: brass for the mechanism and silver for the reflex mirror, by material role (brass is instruments,
  silver is mirrors and optics), at the engineering bench. Upstream was iron.
- **Film**: the emulsion is silver (silver halide); iron nuggets became silver, the gold in colour film became
  silver too (gold is inscription). Iron stays as the spool. Bone meal is the gelatin, gunpowder the nitrate base.
- **Developing from pack chemistry**: vanilla brewing is cut, so the awkward, thick and mundane potions colour film
  needed could never be made. Black and white now develops with a water bottle and salt (`#c:dusts/sodium_chloride`,
  Talbot's salt fix); colour with a water bottle, potash lye (`#c:dusts/potassium_hydroxide`, the alkaline
  developer, Act 1) and salt. Create's sequenced assembly runs the same chemistry faster (fill water, deploy lye,
  deploy salt) instead of potion fluids.
- **Lightroom**: the redstone torch became a red stained-glass safelight (redstone waits for wiring, #22). Printing's
  vanilla XP (2, 4 and 4 per print) is 0 in `pack/config/exposure-server.toml` (rule 8).
- **Flash**: Exposure's flash tag held only the redstone lamp, which is cut; it now also takes the Crafts and
  Additions light bulb (Act 3).
- **Survey photos** are done (#459, Exile Commons `compat/ExposureSurveys`): a photo stamps the room it was taken in,
  and builder commissions read the stamp. Projected prints carry no stamp, so they never satisfy a commission.
- **Loot**: Exposure's five chest modifiers add only photographs and a few film rolls (no gear, coins or XP items):
  kept.
- Hidden: 31 render and state ids (camera states and parts, album and chromatic-sheet fill states, frame-size blocks,
  the flash light block, the active projector) and the broken projector, which nothing in the pack places.

## Immersive Melodies: eleven pastime instruments (#576)

The Bard has two instruments with two song shapes, both Exile Tinkers builds (#542): the **Brass horn** (Act 1,
calls) and the **Lute** (Act 4, held songs). Immersive Melodies' instruments are pastimes: they play songs.

| Instrument | Act | Role | Change |
| --- | --- | --- | --- |
| Trumpet | 1 | Pastime (stood in for the Brass horn until #542) | copper and iron became brass ingot and sheet (brass's role is instruments), at the forge |
| Lute | 4 | Pastime (stood in for the Tinkers Lute until #542) | string became steel (`#c:nuggets/steel`: steel is the first metal drawn to wire) |
| Flute, vielle, tiny drum, bagpipe, didgeridoo | 0 | Pastime: plays songs, no Bard effect | didgeridoo's lapis (Act 3) became blue dye |
| Piano, ender bass | 1 | Pastime | none (note blocks, ender pearl) |
| Handpan, triangle | 1 | Pastime | copper became brass |

The eleven `*_hand` ids are render models (hidden). `pack/config/immersive_melodies.json` stops mobs spawning with
or dropping instruments (upstream: 1% of zombies, skeletons, piglins and pillagers carry one and drop it at 8.5%),
so a lute never drops from an Act 0 zombie before steel. Song uploads stay open to every player (a friends' server).

**The Bard's effect is not here** (#576): the calls, held songs, earshot and Performance XP are the Exile Tinkers
Brass horn and Lute (#542). Immersive Melodies' instruments only play songs, which trains Musicianship (`MelodyPlayMixin`,
#1000); the `bard_songs` hook row is merged into the Tinkers pair.

## Hooks (each an issue to file)

1. **The Bard's calls and songs** (#576): done on the Exile Tinkers horn and lute (`classtools/CallModifier`,
   `SongModifier`, `Earshot`, #542, checked by `ClassToolsGameTest`); no Immersive Melodies hook is needed.
2. **Photographs train Exploration.** What: the first photograph of each biome, structure or named place (Wilderness
   names) pays Exploration once, `ExileXp.awardFirst(player, EXPLORATION, xp, "photo:<place>")`. Why: the camera is
   the survey's instrument (Exploration), and nothing else trains on it. Where: Commons' or Core's listener on
   Exposure's `ModifyFrameExtraDataEvent`, beside `ExposureSurveys`. Done when a first photo of a new biome pays and a
   second does not.
3. **Hung photographs and paintings score as decor.** What: the room scan counts photograph frames (and vanilla
   paintings) as furniture. Why: they are entities, and `FurnitureTable` keys blocks only. Where: Core's room scan
   and `FurnitureTable` (an entity key). Done when a room with a framed photo scores higher than without.
4. **Stations for Exposure's recipes (done, #859).** The camera, camera stand, lightroom and both developing
   recipes (`exposure:film_developing`, which carry the exposed frames over) are named in Core's
   `exile/stations/workbench.json`; the camera trains Engineering 10 and developing Chemistry 10
   (`exile/recipe_skills/photography_*.json`). The four films are poured in the Chemist's lab
   (`exile/workshop_recipes/lab/photography.json`: tub and fire), their grid recipes switched off in the data pack.
5. **Developer and fixer (done, #987).** Tannin is the developer (gallic acid, as in Talbot's calotype) and the films'
   emulsion takes salt beside the silver (silver chloride). Salt alone only stabilises a roll (Act 2): the roll and
   the lightroom's prints from it carry an unfixed mark, and a print carried in daylight under open sky ages after
   six minutes (`chemistry/PhotoFixing`, `mixin/LightroomFixMixin`). Hypo (sodium thiosulfate, `exile_core:hypo`:
   sulfur boiled in the cell's lye, Act 3) fixes for good: `exposure:black_and_white_film_developing_hypo`, colour
   developing and both Create lines use it.

## In-game checks

- Exposure's `[lightroom]` section name in `exposure-server.toml` was read from the jar's bytecode, not a generated
  file: on first launch check that a print gives no XP and NeoForge logs no correction for those keys.
- Developing with tannin and salt (unfixed), tannin and hypo, colour with tannin, lye and hypo, and the Create
  sequenced assemblies load and develop; an unfixed print carried in sunlight ages, a fixed one does not (#987).
- The light bulb fits the camera's flash slot.

## Design calls

1. **Immersive Melodies' other nine instruments.** Options: keep them as pastimes with no Bard effect; give the
   call-shaped ones (bagpipe, ender bass) the horn's calls and the held ones (flute, vielle, piano) the lute's songs;
   cut them. Applied: pastimes (play songs only), so the Bard's two verbs stay on the horn and lute.
2. **Instruments as the Bard's tools now, or only the look of Exile Tinkers instruments later.** Applied until
   #542: the trumpet and lute stood in as the Bard's instruments. Settled (#576): Exile Tinkers built the Brass horn
   and Lute (#542), so the Bard's calls and songs live on them; Immersive Melodies' trumpet and lute join the other
   nine as pastimes (play songs, train Musicianship, #1000). The `bard_songs` hook row is merged into the Tinkers pair.
3. **The interplanar projector** loads an image from a file or URL on the photographer's PC into a print. Options:
   keep it at Act 4; disable projecting (`projecting_enabled`). Applied: kept at Act 4 (a friends' server; prints
   from it carry no survey stamp).

## Requests to other families

- **materials**: a `#c:wires/steel` (steel wire) item for the lute's strings and any later stringed part. Done
  (#858): IE's steel wire, rolled at Act 4, fills the tag and the lute takes it.
- **gear**: the trumpet and lute are Bard tools, not weapons (rule 6 doesn't cut them); when Exile Tinkers builds the
  horn and lute, say whether these merge into them.

## Look-alikes, 1 Dec 2026 (#1403, loose ends: the wild families)

- The glass photograph frame was listed as a dead end. It is hung like a painting (its own entity,
  `GlassPhotographFrameEntity`) and shows the photograph set in it; the row has the verb.
- Three "Camera"s stay (Exposure's, Meadow's tripod camera, which takes its own paper photos and dazzles monsters
  with its flash, and Dusty Decorations' prop) and two "Flute"s (Immersive Melodies' instrument, Supplementaries' pet
  call). Renames are proposed in the pass's report.
