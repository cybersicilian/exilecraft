# Exile Lantern

The pack's own Iris shader pack, written for Exilecraft rather than taken off the shelf. It ships as
`pack/shaderpacks/ExileLantern.zip` and is switched on at first launch (Default Options copies
`pack/config/defaultoptions/extra/config/iris.properties`).

## What it does

| Part | What you see | Where |
|---|---|---|
| Light | Parchment-warm sun, copper-gold low sun, platinum moonlight; lamplight is molten and starglass, never white. Dark rests on soot, never pure black (the art rule). | `lib/atmosphere.glsl`, `lib/lighting.glsl` |
| Shadows | Distorted shadow map, rotated-disc soft filter, normal-offset bias; light through stained glass and ice is tinted (Hearth and up). | `lib/shadows.glsl`, `program/shadow.glsl` |
| Materials | LabPBR 1.3 normal, specular, AO, height and emission maps; GGX sun specular and sky reflections; parallax depth. Textures without maps get a generated relief normal (out to 40 blocks; past that a texel is under a pixel and relief only shimmers) and, from Hearth, generated depth; smoothness and metal come from the block id (`block.properties`: glossy, polished, metal, weathered copper). Rain darkens porous blocks and pools on flat ground. | `lib/pbr.glsl` |
| Wind | Leaves, plants and crops sway, in the shadow pass too. | `lib/wind.glsl` |
| Water | Verdigris depth colour by distance through the water, refraction, rippled normals, Fresnel sky reflections, screen-space reflections from Hearth, a sun glint. | `lib/water.glsl`, `program/composite.glsl` |
| Sky | Our own gradient, the broken starfield with dark gaps where stars fell, and the Hollow Star: a fixed dark disc with an inward-curling starglass corona, visible day and night. Vanilla's sun and moon stay, tinted. | `lib/stars.glsl`, `program/gbuffers_sky.glsl` |
| Places | Six rings round the Sunken Foundry (Wake, Settling, Frontier, Hardlands, Outlands, Beyond; radii from `docs/worldgen.md`) each with its own fog, sky, grade and sunbeam strength, blended over 180 blocks; biome weights (swamp, dry, cold, forest, jungle, mushroom) on top. Inside the Foundry the air turns soot-red. The Nether is soot above and molten below, with heat haze that comes in gusts over lava and fire (see below); the End and the Dark Realm are near-black void with the Hollow Star; each Reach has its own air. The other mods' worlds have their own too: the Aether's thin cold-gold air over the clouds, the Twilight Forest's violet dusk with moss-green mist, the Otherside's sculk-teal soot under its stone sky, and the airless Moon and deep space (Cosmonautics), with no fog and stars by day. Any other world (pocket dimensions, AE2 spatial storage, Ars jars) gets the plain overworld air without the rings or the Foundry. | `lib/atmosphere.glsl`, `dimension.properties` |
| Storms | Rain thins near the lens so what you fight stays in view; splashes and drips in the wet are pale water, not blue squares; a lightning bolt is an additive blue-white glow that flickers, its branches showing (#2099). | `program/gbuffers_misc.glsl` |
| Resonance and the Foundry | Resonance glows (cryopods, Keeper seal, gates) breathe together on one 11 s cycle, only on their blue-white texels. Foundry stone keeps a banked ember in its mortar. | `lib/lighting.glsl` |
| Grade | Mip bloom (tent-filtered wide rings, a faint veil, a soft glow from what is brighter than paper white), eye-adapted exposure, filmic curve, contrast-adaptive sharpening (**Sharpen** 0-3 on the Lens screen, default 2), umber shadows and parchment highlights per place, warm vignette like a page edge, a fixed paper-fibre grain, dither. | `program/final.glsl` |

## Quality tiers

Memory: shaders run on the GPU, so the Java heap (`-Xmx`) does nothing for them; keep the pack's heap as it is (8 GB is
the hard cap, and 5.5 GB or more lets Auto pick shaders at all). On a Mac the real lever is pixels: a Retina screen
renders four times the pixels of its scaled size (#1332).

Where the time goes, cheapest first to cut: the shadow pass draws the world a second time (shadow distance, and
whether block entities cast shadows); terrain pixels pay for map reads, generated relief, shadow taps and specular;
composite and final are a fixed cost per screen pixel. Matte surfaces skip the sky-reflection lookup, shadowed
faces skip the sun highlight, and generated relief stops at 40 blocks.

Pick one in Video Settings > Shader Packs > Exile Lantern > Profile.

| Tier | For | Shadows | Materials | Extras |
|---|---|---|---|---|
| Candle | weak laptops, busy bases | off | resource maps, specular | no bloom, no wind, no parallax |
| **Lantern** (default) | most machines | 2048, 96 blocks, 4 taps | maps + generated relief, parallax on mapped blocks | bloom, wind, heat haze, sky reflections |
| Hearth | strong GPUs | 3072, 128 blocks, 8 taps, tinted | + generated depth everywhere | sunbeams, screen-space water reflections |
| Starglass | screenshots | 4096, 160 blocks, 16 taps | 32 parallax steps | 24-step sunbeams |

Mac notes: everything is GLSL 4.10 compatibility, which Iris turns into the core profile macOS allows; no compute
shaders, SSBOs or image writes. The Nether, End, Kiln, Dark Realm and Otherside have no shadow pass at all.

## Heat haze

In the Nether, the Kiln and the Foundry's deep halls the air shimmers over heat, now and then, never as a steady warp
of the view (Ian, 2026-11-29: the old always-on haze read as "screen shake... too much and too consistent").

- **Where:** `gbuffers_lit` writes `surfaceHeat()` into `colortex1.b`: lava 1.0, flames 0.45, Foundry stone 0.3,
  anything right against a light-15 source up to 0.3. Composite gathers it from the pixel and a short column below
  it on screen, because heat rises. Away from heat there is only an 8% floor.
- **When:** a slow noise shared by the whole view, mixed with a noise drifting over world position, opens the haze in
  gusts of a few seconds with calm stretches between. Eyes in lava are always hazed.
- **How much:** fine ripples, at most about 2 px at 1080p at full heat with the slider at 1.0, and none within 2 blocks of the camera.
  **Heat Haze Strength** (World screen, 0.25 to 2.0) scales it; the **Heat Haze** toggle turns it off.

## Distant Horizons

`dh_terrain` and `dh_water` (`program/gbuffers_dh.glsl`) draw DH's far land with the shared lighting, no maps or
shadows. Composite reads `dhDepthTex0/1` where the near world is empty and fogs far land with the same `fogFor()`;
`fogFar()` pushes the fog's closing edge out to DH's render distance. The client supplies the act’s distant fog range in `exileActFog`. Its fade begins at or beyond ordinary render distance. The loaded-chunk cover still works without distant terrain. Everything is behind Iris's `DISTANT_HORIZONS`
macro, so the pack is unchanged without DH. The pack ships DH again (client only, budgeted, 2026-12-08).

`dh_generic` draws DH's own objects: its clouds, shaded and coded like `gbuffers_clouds`, and far beacon beams
(DH's ILLUMINATED material), which glow like `gbuffers_beaconbeam`. It has to exist: without it Iris hands DH a
null generic program and DH turns its whole renderer off with a NullPointerException (2026-12-10). Not yet
compiled by Iris; fps cost not measured (#232).

## Keys

The pack moves the shader keys off the letters: **F8** toggles shaders, **F7** opens the shader pack picker,
**Ctrl+F8** reloads. See `pack/tools/keybinds/` for every other default (#205).

## Working on it

```
python3 shaders/build.py validate   # compile and link every program, every world, every tier (glslangValidator)
python3 shaders/build.py all        # validate, write the zip, refresh pack/index.toml
```

```
python3 shaders/block_ids.py        # re-sort every modded block into the material ids (after adding mods)
```

`block_ids.py` reads the jars `pack/tools/boot-test.sh` installed in `pack-run/` and the Exile mods' resources, and
writes `exile-lantern/block.mods.properties` (checked in, so building needs no jars). A block's group comes from its
data: a `lit` state (it glows only when lit), a `half` state (tall plants), its model's parent (leaves, cross, crop)
and the pickaxe-mineable tag (only stone and metal get a sheen), with the name to tell a lantern from a crate.
`build.py` appends it to `block.properties` in the zip; an id the hand-written `block.properties` names always keeps
its hand id, so put a correction there. Run it after a wave of mods, then `build.py all`.

Every command first runs a lint for Iris rules glslangValidator can't see: a boolean option must be tested with
`#ifdef`/`#ifndef` somewhere (Iris ignores `#if defined` when listing toggles), and a custom uniform must read
`uniform.<type>.<name> = <expression>`. Both mistakes were in the first build and showed up in Iris's log.

The source is `exile-lantern/shaders/`: `lib/` (shared code), `program/` (one file per program kind), the
properties files and `lang/`. The world folders (`world0/`, `world-1/`, ...) are generated stubs that set
`DIMENSION` and include a program, so every program exists once. Edit the source, then run `build.py all`; never edit
the zip.

`preview/` runs the real sky and final programs in headless Chromium for quick looks without the game
(`python3 shaders/preview/make_glsl.py /tmp/el.json && node shaders/preview/preview.js /tmp/el.json scenes.json out/`).
It cannot show lighting, shadows, fog, water or materials.

## For texture artists

Ship LabPBR 1.3 maps beside each texture in the mod's own assets: `foo_n.png` (RG normal, DirectX Y-down; B AO; A
height, 255 = surface, never 0) and `foo_s.png` (R perceptual smoothness; G F0, 230-237 preset metals, 255 = metal
tinted by the albedo, used for brass, bronze and coins; B porosity 0-64 or subsurface 65-255; A emission 0-254,
255 = none). Resonance texels need no emission map: the shader finds the blue-white and breathes it.

## Dimension ids

`dimension.properties` maps each world to a folder, and `lib/common.glsl` sorts the folders into classes (`HAS_SKY`
and `HAS_SUN`, `WORLD_HOT`, `WORLD_VOID`), so a new world is one `DIM_` id, one line in `build.py`'s `WORLDS`, one
place in `currentPlace()` and one line here. The overworld alone is `world0`; `*` goes to `elsewhere`. The Aether
(`aether:the_aether`), Twilight Forest (`twilightforest:twilight_forest`), Otherside (`deeperdarker:otherside`) and
Cosmonautics' `rocketnautics:moon` and `deep_space` ids come from their jars. Creating Space's planets are cut, so
they fall to `elsewhere`. The Reach folders keep the names they were drawn under and point at the
dimensions `exile_frontier` registers (#233): `gearward` is `exile_frontier:stillwork`, `kiln` is `glassmelt`,
`stormwire` is `strikefields` and `prism` is `long_noon`. The Dark Realm is not registered yet; its folder points at
`exile_frontier:dark_realm`, the id the music and the portal windows already name. The Hollow Star is drawn the same
at every act: a shader cannot read progression, and no hook hands it the act (DESIGN-CALLS § needs-ian sweep of
2026-12-13, call 2).
