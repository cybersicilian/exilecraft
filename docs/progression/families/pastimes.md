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

## Immersive Melodies: the Bard's two instruments, and the rest as pastimes (#576)

The design has two Bard instruments with two song shapes: the **Brass horn** (Act 1, calls) and the **Lute** (Act 4,
held songs). Immersive Melodies already does the playing, songs, animation and earshot; the Bard needs the effect.

| Instrument | Act | Role | Change |
| --- | --- | --- | --- |
| Trumpet | 1 | **The Brass horn**: calls, one blast spends Inspiration on an instant effect | copper and iron became brass ingot and sheet (brass's role is instruments), at the forge |
| Lute | 4 | **The Lute**: held songs, the effect lasts while you play | string became steel (`#c:nuggets/steel`: steel is the first metal drawn to wire) |
| Flute, vielle, tiny drum, bagpipe, didgeridoo | 0 | Pastime: plays songs, no Bard effect | didgeridoo's lapis (Act 3) became blue dye |
| Piano, ender bass | 1 | Pastime | none (note blocks, ender pearl) |
| Handpan, triangle | 1 | Pastime | copper became brass |

The eleven `*_hand` ids are render models (hidden). `pack/config/immersive_melodies.json` stops mobs spawning with
or dropping instruments (upstream: 1% of zombies, skeletons, piglins and pillagers carry one and drop it at 8.5%),
so a lute never drops from an Act 0 zombie before steel. Song uploads stay open to every player (a friends' server).

**The hook Exile Core needs** (`mechanic:immersive_melodies:bard_songs`, #576): a guarded compat class (loaded only
with Immersive Melodies) that reads the server-side play state, `InstrumentItem`'s playback and the
`ItemActionMessage` start and stop, for the trumpet and lute only. On a trumpet's first note it spends Inspiration and
applies the call to players within the mod's earshot (`maxAudibleDistance`, 48 blocks); while a lute keeps playing it
holds the song's effect on them. Each use trains Performance (Summoning until the 30-skill layout, #547) and playing
to an audience fills Inspiration. Effects are data (a call or song id per instrument) so the Exile Tinkers horn and
lute, when they exist, use the same table.

## Hooks (each an issue to file)

1. **The Bard's calls and songs** (above, #576). Done when a trumpet blast gives a nearby ally the rally effect and
   costs Inspiration, a lute's held song lasts only while it plays, and both pay Performance, shown in a GameTest or
   client check.
2. **Photographs train Exploration.** What: the first photograph of each biome, structure or named place (Wilderness
   names) pays Exploration once, `ExileXp.awardFirst(player, EXPLORATION, xp, "photo:<place>")`. Why: the camera is
   the survey's instrument (Exploration), and nothing else trains on it. Where: Commons' or Core's listener on
   Exposure's `ModifyFrameExtraDataEvent`, beside `ExposureSurveys`. Done when a first photo of a new biome pays and a
   second does not.
3. **Hung photographs and paintings score as decor.** What: the room scan counts photograph frames (and vanilla
   paintings) as furniture. Why: they are entities, and `FurnitureTable` keys blocks only. Where: Core's room scan
   and `FurnitureTable` (an entity key). Done when a room with a framed photo scores higher than without.
4. **Stations for Exposure's grid recipes.** The camera to `exile:engineering_bench`, the films and the developing
   recipes (`exposure:film_developing`) to `exile:alchemy_bench`, the lightroom to `exile:carpentry_bench`
   (`exile/stations/*.json`, Core owns them).

## In-game checks

- Exposure's `[lightroom]` section name in `exposure-server.toml` was read from the jar's bytecode, not a generated
  file: on first launch check that a print gives no XP and NeoForge logs no correction for those keys.
- Colour developing with lye and salt in the crafting grid, and both Create sequenced assemblies, load and develop.
- The light bulb fits the camera's flash slot.

## Design calls

1. **Immersive Melodies' other nine instruments.** Options: keep them as pastimes with no Bard effect; give the
   call-shaped ones (bagpipe, ender bass) the horn's calls and the held ones (flute, vielle, piano) the lute's songs;
   cut them. Applied: pastimes (play songs only), so the Bard's two verbs stay on the horn and lute.
2. **Instruments as the Bard's tools now, or only the look of Exile Tinkers instruments later.** Applied: the
   trumpet and lute are the Bard's instruments now (rule 9: the Tinkers horn and lute aren't built), gated by act;
   when Exile Tinkers builds them, these become their renderer and song player or are merged.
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
