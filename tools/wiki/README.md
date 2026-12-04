# Starfall Wiki

A Terraria-wiki-style site for the Friendsgiving 2027 pack: a page per item, block, mob, boss, place, town folk resident, brew, ingredient, food, material, species, skill, perk, feat and background, with infoboxes, recipe tables ("Crafting" and "Used in"), drop tables, navboxes, categories, search and progression guides. Generated entirely from the repository, so it regenerates as content changes.

- Published: https://claude.ai/artifact/1sJisFTpNyRpw1MKppP9h4
- Look: the pack's UI kit (dark parchment, brass trim, Resonance blue), Pixelify Sans headings, light and dark themes.

## Sources

| Source | Gives |
| --- | --- |
| `mods/*`, `datapacks/*` (`assets/<ns>/lang`, `models`, `blockstates`, `textures`) | Every registered item, block and entity, its name and its sprite (flat items, isometric blocks, skin faces) |
| `data/<ns>/recipe` (all mods, Oritech's generated ones too) | Recipe tables. Shaped, shapeless, furnace family, stonecutter, smithing, and any machine recipe with `ingredients`/`input(s)` and `result(s)`/`output(s)`. Recipes for machines of mods not listed in `wiki.json` are skipped |
| `data/<ns>/tags` | Tag slots that cycle through their members |
| `data/<ns>/loot_table` | Block drops, mob drops, loot chests ("Obtained from") |
| Exile Core `data/exile_core/exile/*` | Skills (bonuses, unlocks, perk constellations, XP sources), perks, feats, backgrounds, foods (calories), kitchen recipes, alchemy effects, ingredients (cauldron map paths), finishes, machine XP |
| Exile Frontier `exile/bestiary`, `exile/foundry_spawns`, `residents`, `worldgen/biome` | Bosses and mobs (lore, behaviour, bestiary tiers, weaknesses), Foundry spawns, town folk (arrival, shop, quotes), biomes (climate, colours) |
| `datapacks/exile-ores/.../ore_table.json` | Ore heights, vein sizes and acts |
| Design document export, `tools/encyclopedia/src/*.md` (shared with the Compendium) | Planned content from the tables listed in `wiki.json` → `tables`, the 12 acts, and the guide pages in `wiki.json` → `guides` |
| Progression ledger, `docs/progression/ledger/*.csv` (+ Core's expanded `exile/progression/*.json`, `datapacks/exile-progression`) | Act, gate, change, station, skill and level for every id; pages for third-party items, mobs, structures and mechanics; glob rows as Set pages with their members; family notes and design calls as guides. Rows whose change is cut, hide or merge, and ids in `c:hidden_from_recipe_viewers`, get no page: they are listed on "Removed content" with their replacement |
| `pack/mods/*.pw.toml` | A page per third-party mod in the manifest |
| `wiki.json` → `art` | Approved concept art from the Art Gallery, shown in infoboxes |
| `wiki.json` → `art_packs` (`tools/wiki/art/pixellab-art.zip`) | The art pipeline's finished PixelLab art (fg27-art `out/S5`, `out/S4/*/assets`, resource-pack layout). It replaces placeholder models and textures, the repo's own included. Refresh with `python3 tools/wiki/sync_art.py` on the Mac (reads `~/Documents/Projects/fg27-art/out`, writes the zip only when the art changed), then commit |
| Minecraft 1.21.1 client jar and the pack's mod jars (`fetch_jars.py` → `tools/wiki/.jars`, gitignored), and the jars they bundle (`META-INF/jarjar`) | Vanilla and third-party names, models and textures, so every item, block and mob shows its real sprite; fluid tags (`c:crude_oil` draws a member fluid); which mods are installed; ChemLib's `data/chemlib/elements.json` (atomic numbers, symbols, colours) for the Chemist's Chart |
| `tools/wiki/portraits/<ns>/<entity>.png` | A picture of a mob or boss drawn by code (a render, an in-game shot): its icon, ahead of anything guessed. Dropping a file in is enough. The Foundry Keeper, Tolling Ring and Loose Bell come from the art pipeline's previews (fg27-art `out/05b/preview/*_three_quarter.png`, cut to 128 px on a clear background) |
| `wiki.json` → `looks` | How a code-drawn entity looks in game when it has no model or portrait: `{like: <vanilla mob>, texture?}` draws a vanilla Bedrock model with a texture (Twilight Forest's boar is a pig with `wildboar.png`), `{item: id}` an item's sprite (projectiles, the Gale Orrery's clock), `{texture: key}` a flat texture, `{face: key}` a skin's face. Also fixes ledger ids that name a vanilla thing loosely (`minecraft:scute`). Keep it in step with the mods' renderers |

Mobs with no model, portrait or look show their spawn egg, as the inventory does.

With the mod jars read, two more kinds of ledger row get no page and are listed on "Removed content": **not in pack** (a third-party namespace no installed jar has, e.g. Create Aeronautics after #203) and **not an item** (a third-party id with no item model, block model or blockstate: a lang string, loot table or misspelt id). Optional tag entries (`"required": false`) that name an unregistered item are skipped, so placeholder ids such as `exile_core:cordage` make no page.

With the ledger present, only progression content gets a page: a third-party item, block, mob or food needs a ledger row (Exile mods and design content always count). Variants of one thing share a page with a Variants table: ids that differ by variant words (colours, woods, orientations, states), by one material or family word across four or more siblings (`budding_<ore>`), or that share their first two words across four or more ids. Material forms (ingots, dusts, ores) keep their own pages.

Every form of one material (ore, deepslate ore, raw, raw block, crushed, dust, small dust, clump, gem, ingot, nugget, plate, sheet, block, molten bucket), from every mod, shares the material's page, with a Forms table; recipe slots keep each form's own name and sprite.

A page made from data merges with a design-document row of the same name (case, "the" and apostrophes ignored), so a boss that exists in code keeps its design notes.

## Hands-on guides

`guides/*.md` are the "By hand" guides (knapping, clay forming, pit kiln, fire, casting, forging, stockpiles, cauldron). The first line is the title, a `>` line the blurb; the rest is Markdown with placeholders filled from Exile data at build time:
`{{item:ns:id}}` an item link, `{{recipes:<type>}}` every recipe of that type (knapping and clay forming draw as pattern and voxel galleries), `{{figure:knap|clay|kiln|fire|cast|forge|stockpile|cauldron}}` a drawn figure, `{{fuel}}`, `{{stockpiles}}`, `{{stones}}`, `{{map:<base>}}`, `{{maps}}`, `{{firestages}}`, `{{grades}}`, and the numbers `{{kilnfuel}}`, `{{campfiremax}}`, `{{ropeper}}`, `{{percell}}`. `read_hands_on()` turns `exile/knapping`, `clay_forming`, `kiln_firing`, `crucible_melting` and `mould_casting` into recipes, so every item page shows them too.

Ledger rows reach readers through `ledger_public()`: how to get it (gate), where it is made (station, linked with its icon), the skill and level, and what replaced it. Change, mechanism, family and dev notes stay out; `player_text()` keeps only the note sentences that read as game facts.

## Build

```
python3 tools/wiki/build.py            # writes tools/wiki/dist/{index.html,data/wiki.json,data/sprites.json}
python3 tools/wiki/build.py --check    # report only
python3 tools/wiki/build.py --inline   # also dist/wiki-inline.html, one file you can open locally
python3 tools/wiki/fetch_jars.py       # client + mod jars into tools/wiki/.jars (build.py reads that folder by default)
python3 tools/wiki/build.py --vanilla ~/path/to/client.jar --jars ~/path/to/mods   # or point at jars you already have
python3 tools/wiki/build.py --ledger-root ../other-checkout   # read the ledger (and exile-progression data pack) from another checkout, e.g. an unmerged branch
```

Python 3.12+, no packages. `dist/` is gitignored.

The page is `template.html` (markup) plus `web/*.css` and `web/*.js`; `build.py` inlines them into `dist/index.html`, joining the scripts in name order inside one strict IIFE, so each file is a plain script body and the site stays one page plus its data. The wiki's periodic table is the design's **Chemist's Chart** (`#periodic-table`, drawn by `web/chart.js`) as a star chart: the fallen star at the centre, acts as rings going outward (the act an element can first be isolated in), families as sectors (`elements.py` → `family`: life, earth and salts, working metals, precious and heavy, Starfall). It holds only the elements the pack uses: the ones the ledger names (`chemlib:<element>` and its forms, with the ledger's act) and the ones some item's makeup holds (drawn dashed when no ledger row isolates them yet, at the act of the first item that holds them), plus the six Starfall elements from the design doc (`design.md` → Chemistry and alchemy, `materials.md` → Fantasy elements). An element with no page links the material it comes from (`wiki.json` → `chart_sources`). `elements.py` also keeps the standard 18-column positions (`python3 tools/wiki/elements.py` self-checks both).

**Makeups.** Every item has a makeup, the elements it is made of (design doc, Chemistry and alchemy). `makeup.py` (independent of the wiki; `python3 tools/wiki/makeup.py` self-checks it) solves them: raw materials from the word rules in `makeup.json` (ores are their minerals, wood is C H O, redstone is cinnabar with Fulgurium; a ChemLib element's name is a rule too), then everything made takes the elements of its main recipe's inputs, then breakdown recipes (crushing, recycling), the item's tags and weak shape rules fill what is left. It reads the repository's recipes and the mod jars' (jar recipes and tags are used for makeups only; pages still show the repository's). Item pages show the makeup as element chips in the infobox; the chart's card lists what each element is in. The build writes `dist/data/makeup.json`, and `--makeup-out mods/exile-core/src/main/resources/assets/exile_core/makeup.json` writes the copy Exile Core's tooltips read (`chemistry/client/MakeupTooltips`), so the wiki and the game agree. Rebuild it with the jars present (`fetch_jars.py`) whenever recipes or `makeup.json` change; without the jars most mod items get no makeup. To fix an item's makeup, add or reorder a rule, or set it under `fixed`.

## Publish

**Website.** `.github/workflows/wiki.yml` rebuilds the wiki on every push to `user/Ian` that touches content and deploys it to GitHub Pages at https://cybersicilian.github.io/friendsgiving-mc-27/ (Pages turned on 2026-11-29; one-time setup: repo Settings → Pages → Source: GitHub Actions; Settings → Environments → github-pages must allow the `user/Ian` branch). All links and data paths are relative, so the subpath works. For a custom domain, set the repository variable `WIKI_DOMAIN` (e.g. `starfall.iancaltabiano.com`), add a DNS `CNAME` record pointing at `cybersicilian.github.io`, and enter the domain under Settings → Pages.

**Artifact.** 
Publish `tools/wiki/dist/index.html` with the Artifact tool, passing `files: {"data/wiki.json": "tools/wiki/dist/data/wiki.json", "data/sprites.json": "tools/wiki/dist/data/sprites.json"}` and the wiki's `url` so the link stays the same.

## Refresh the design document first

The design tables come from `tools/encyclopedia/src/`. Refresh it as the Compendium's README says (Claude Docs `export` per tab), then rebuild both.

## Adding a source

- A new design-doc table: add `{file, heading, type, title}` to `wiki.json` → `tables` (`sub` sets a subtype, `drop` hides columns, `act` sets a fixed act).
- A new guide: add `{slug, title, blurb, from: [[file, heading], ...]}` to `guides`. Slugs must be plain `a-z0-9-`.
- A new Exile data folder: add a reader in `build.py` next to `read_food`/`read_frontier`.
- A new mod namespace: add it to `wiki.json` → `mods`.
- A hand-made group (e.g. Coins: one coin per metal plus its placed pile): add `{title, kind, ids: [globs], order: [words], about_heading, about}` to `wiki.json` → `families`.

## Gotchas

- Hash links: only `#slug` works inside an artifact. Slugs come from page titles; a clash appends the mod's short name.
- Icons are rendered, not screenshotted: `models.py` projects Java model elements and GeckoLib/Bedrock geometry the way the inventory draws a block (pitch 30, yaw 225) into textured quads (`dist/data/models.json`); the page draws them on a canvas. Full cubes use a cheaper three-texture cube. Vanilla mobs use Mojang's Bedrock geometry (`fetch_jars.py` fetches it); mobs with neither show their texture's face.
- In-game text: tooltips, Create ponder steps and advancements from every lang file become "In-game description", "How it works" and "Advancements" sections.
- Locally, `fetch_jars.py` needs Mojang, Modrinth and forgecdn; the cloud sandbox can't reach them. A zip of the jars' assets in `tools/wiki/.jars` works too (read like a jar).
- Animated textures show their first frame.
