# Starfall Wiki

A Terraria-wiki-style site for the Exilecraft pack, built as static pages (one HTML file per page, javadoc-style): a page per item, block, mob, boss, place, town folk resident, brew, ingredient, food, material, species, skill, perk, feat and background, with infoboxes, recipe tables ("Crafting" and "Used in"), drop tables, navboxes, categories, search and progression guides. Generated entirely from the repository, so it regenerates as content changes.

- Published: https://cybersicilian.github.io/exilecraft/ (GitHub Pages, from `main`)
- Look: the pack's UI kit (dark parchment, brass trim, Resonance blue), Pixelify Sans headings, light and dark themes.

## Player Copy

Write about what players can do in the game today. Keep history, proposals and implementation notes in the reference edition. Start each task with the materials, location or decision the player needs first.

- Put the guide in `player/<guide-slug>.md` and register its title, blurb, section and lowercase search topics in `wiki.json`. Keep existing slugs stable. Use `player_only` for a route without an internal reference chapter.
- Use `##` for sections. Long guides get jump links. Link a specific title with `[[Flint]]`, a registry ID with `[[exile_core:yarrow|Yarrow]]`, another guide with `[[guide-fire|light a campfire]]` or a Ledger step with `[[adv:exile_core:landfall/weave|Woven Panel]]`. Paths and IDs remain separate from the optional sixth search field for topics. Check deliberate links in the full render. A missing item in a partial build remains plain text.
- Keep Getting Started short. Link to the Landfall catalogue, diagrams and detailed tasks. The player render rejects a starter above 16 KiB or ten table rows. Its regression test expects four steps with no table.
- Insert a data table with a token on its own line, e.g. `{{meals}}`. `player_tables.py` reads the game’s knapping patterns, pottery costs, metal pours, kitchen batches, ore ranges and character options. `player/encounters.json` supplies summoning and combat advice keyed by entity ID. The game determines the order on the Reckoning Board.
- `player_sources.py` reads matching Ledger sources, demonstrations, hints, town arrivals, remedies and specimen records. `player_content.py` adds the relevant instructions and guide links after the article index exists. Prefer a verified source, drop, recipe or use over a generated restatement of the title. Keep distinct forms of a material separate.
- `--reference` preserves the internal design sections, draft pages, Ledger notes, skill gates and compatibility details. The public map omits pending steps and their prerequisite links. The public item lookup lists only equivalents that lead to real pages.

Run the offline checks with `python3 -B -m unittest discover -s tools/wiki -p 'test_*.py'`. After rendering, run `python3 tools/wiki/check_links.py tools/wiki/dist` and try the first-night, campfire, illness and crafting searches on a phone and desktop.

## Skill Pages

Skill pages use the game’s Ledger artwork. The class and character tables share the same sprite cache.
Every perk keeps a permanent link on its skill page. Use the branch order from the skill data and honor
explicit prerequisites. Keep each effect, equipment requirement and action available without JavaScript.
Check the horizontal and vertical graphs with the keyboard and a direct link to a perk. Run the skill
tests whenever the game adds icons or changes a branch.

## Large Lists

The public renderer flags pages over 192 KiB. Keep the first page at its original address. Put counts on the overview and link to the complete catalogue.
A directory has 60 entries per page. Its letter links and page arrows work without JavaScript. Filtering loads
only that directory’s index. Test Act 0 separately because zero is a real value.

Each result owns a recipe grid. Long **Used In** lists link to the exact grid, including recipes beyond the
first page. Preserve each recipe ID when changing its presentation. The Field Guide uses the same page turns.
Trial totals, backup and restore always cover every walkthrough, including the ones outside the visible slice.

## Recipe Chains

The public build reads `server_routes.json` for the heat routes observed on the first tick and the
previously published recipe IDs absent from the server. The heat list includes only public ingredients and results. Each heat row records the chosen recipe ID, type, input, output, quantity,
station and ticks. Refresh the snapshot with the matching pack when recipes change. Check all inputs
through the hearth and kiln before replacing it. Station and kitchen bills come from their own data tables.

The build applies the pack's recipe rules and the progression ledger before creating recipe links.
Cut, hidden and merged items are excluded from ingredient options, outputs, tags and intermediate recipes.
For heat processing, the blast table takes priority over firing. Explicit pottery recipes take priority
over fallback kiln recipes. Check the four raw iron, iron ore, deepslate iron ore and Galena routes
against the Blast Furnace Hearth article and the generated `recipe-index.js`.

The branching icon opens a [Recipe Chain](https://cybersicilian.github.io/exilecraft/recipe-chain.html?recipe=exile_core:station/workbench)
for that result and method. **Used In** links each result to its exact grid. Follow the station name to
its article or its recipe list. To change a process in the graph, open the numbered dropdown beside
the station. The number counts available recipes. An intermediate can also use stock. Changing its
process updates every use of that item. The batch size and other choices stay in the URL.

Tags lead with a plain name such as **Any Wood Plank**. Hover or focus the label for examples and
the exact ID. Click or tap the label or a marked square to search the
full list. In **Used In**, filter by item, station or tag, including full IDs like #exile_core:tools/saws.
**⇄** marks alternatives that aren't a single tag. A greyed entry belongs to the tag but
fails another requirement. On an article, the name opens the member's page when available. The graph
icon beside an accepted member pins it to that recipe. In the graph’s process list, choosing a member
selects both the method and that ingredient. **‹ Processes** returns to the same search and position.
A substitution affects the chosen slot. Matching slots carry choices across processes.

The grid and the graph use the same ingredient predicates and recipe station resolver. The wiki
runs the progression tool’s station assignments against the pack, including tags and grid dimensions.
Keep named machine mappings in `wiki_stations.py`. Regenerate the source snapshot after assignment
changes. `recipe_parts.py` writes a small, content-addressed list for each distinct ingredient choice.
Only the graph loads the full recipe index. Keep `ingredients/` with downloaded pages.

The complete data pass uses JDK 21 and the hash-checked Gson library to replay the progression tool’s
manufacturing transformations. It reads built-in NeoForge tags, mod jars, then the pack. No game is run.
A local art-only jar directory without the two inputs under `wiki/` skips that replay. Use the managed input
directory when comparing quantities. `recipe_materials.py` reads station bills and tool definitions. Wooden
Part Builder methods describe the default plank material. Dynamic material combinations, fuel, wear and power
are outside these counts. An unknown producer, empty tag, chance yield or stock-dependent conversion is
identified in the plan. Existing static recipe grids remain usable without the graph.

`recipe_chain.py` writes the shared versioned book. Only the chain page loads it. Registry IDs distinguish
items on the same article. The DOM-independent planner merges demand before whole-batch rounding, and the
layered layout accepts node sizes from the view. The recipe tag list and accepted predicate are separate.
Run `node --test tools/wiki/test_recipe_plan.cjs` in addition to the Python tests. To preserve older page
numbers when lists shrink, keep their slugs under `EARLIER_PAGES`. The shared script checks the current
recipe routes only if a saved fragment is absent.

## Item References and Tag Names

- `tag_names.py` supplies the same name to the grid, guides, tooltip, search, picker and graph.
  Use the full registry key when membership changes across namespaces or registries. Keep the ID
  for matching, sharing and verification. Empty groups and ingredient restrictions remain visible.
- `item_links.py` decorates existing destinations and repeated, unambiguous mentions. Prefer structured
  IDs and full names. `reference_context.py` supplies the few contexts that identify a namesake.
  `field_items.py` pairs a short step caption with its illustration. Preserve explicit destinations,
  code, IDs, labels and controls. Validate repeated prose and the filtered version of the same table.
- `inventory_pages.py` gives otherwise unlisted ingredients their recipes and tags. An exact member,
  variant, replacement or recipe reference opens its own row. Hidden members are still inspectable.
  Add a category and its item tag to "catalogue_tags" in wiki.json to make the whole family
  browsable. Its recipes remain available even when no current recipe requires that family.
  Keep them out of the active catalogue and prefer visible alternatives when choosing an input.
- Wildcard member lists can include model parts, block states or names found only in language files.
  Preserve these IDs for search and saved links without suggesting that a player can hold them.
  For runtime models, `collection_art.py` uses the model's own layers or a captioned in-game example.
  Check the rendered member row as well as the icon on its article.
- Use the game's item model, texture layers, material and tint data. `brew_art.py` applies bottle and
  coating colors. `inventory_art.py` handles liquids and spawn eggs. `egg_art.json` records egg models
  and registered base and spot colors. `model_boxes.py` and `wildlife_models.py` read static Java model
  definitions, with no game launch. Caption representative images. Private Terramity art stays out of
  Pages. `pack_figures.py` supplies original diagrams and identifies pictured ingredients.
- `special_models.py` projects the block entity atlases used by beds, chests, heads and banners.
  Keep the model's particle texture separate from the inventory image. Check colour variants and
  overlapping parts such as chest latches against the client models at inventory size.
- Run `python3 -m unittest discover -s tools/wiki -p 'test_*.py'` and the Node tests above. Check the
  generated site with `tools/wiki/check_links.py`. Try a repeated guide reference, a colored brew,
  a recipe with two processes and a tag with both visible and hidden members. Check desktop hover,
  touch, Tab and Escape, the tag ID and ordinary name, and the final URL after a substitution.

### Image Credits

Oritech uses assets from [YCar, Gecko and the Techarium team](https://github.com/Ycarx/artoftecharium)
under [CC BY-NC 4.0](https://creativecommons.org/licenses/by-nc/4.0/) and
[malcolmriley](https://github.com/malcolmriley/unused-textures) under
[CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). See the
[pack fork's image credits](../../mods/oritech/README.md#credits). Icons show these in-game assets
rendered at inventory size, with cropping, tinting and model projection where applicable.

## Wiki Inputs

A full `fetch_jars.py` run records the verified filenames in `wiki-jars.txt`. This keeps earlier versions in
the shared cache out of the published recipes. For a manual selection, pass `--jars` a separate directory
without that manifest. A Bedrock-only fetch leaves the existing selection alone.

## Exilecraft Field Guide

The [Field Guide](https://cybersicilian.github.io/exilecraft/field-guide.html) is part of the static site.
Edit the section list in `field/sections.json` and the corresponding walkthroughs in `field/sections/`.
These files and `field/media/` are the publication sources. The site needs no access to the printed books,
players' saves or a game server. Use player-facing text only. Each figure identifies its edition and whether
it is a screenshot, model or diagram. Include a text description and keep the aspect ratio.

Keep a walkthrough’s ID and slug stable. Other entries refer to its ID, and bookmarks and local trial notes
use its slug. When steps differ by edition, give the new procedure a separate URL, link both directions with
`versions` and set `newer` on the earlier entry. Preserve warnings and distinguish direct checks from rule
tests. Use `targets` for registry IDs and `articles` for specific existing wiki slugs. The generator links
them in both directions and skips missing articles. The guide’s skill comparisons are opt-in on each
walkthrough. The Skills category lists every skill with its training methods, bonuses and perk choices by level.

`python3 tools/wiki/test_fieldguide.py` checks routes, fragments, media, comparisons and editions.
`node --test tools/wiki/test_field_timing.mjs` replays the recorded hand timing and quern trials.
After adding entries, update the coverage totals in the tests and run the regular build and link checks.
Keep player trial notes out of the source data. The browser stores them locally and can export a JSON backup.

## Sources

| Source | Gives |
| --- | --- |
| `mods/*`, `datapacks/*` (`assets/<ns>/lang`, `models`, `blockstates`, `textures`) | Every registered item, block and entity, its name and its sprite (flat items, isometric blocks, skin faces) |
| `data/<ns>/recipe`, in the mod jars and the repository (Oritech's generated ones too) | Recipe tables. Shaped, shapeless, furnace family, stonecutter, smithing, and any machine recipe with `ingredients`/`input(s)` and `result(s)`/`output(s)`. A repository file replaces the jar's of the same id, so the data packs' empty removal files take a mod's recipe out; NeoForge load conditions are evaluated against the installed mods (`jardata.py`), so compat recipes for absent mods stay out. Recipes for machines of mods no ledger row or `wiki.json` lists are skipped |
| `data/<ns>/tags`, jars then repository | Tag slots that cycle through their members |
| `data/<ns>/loot_table`, jars then repository (one table per id) | Block drops, mob drops, loot chests ("Obtained from") |
| `docs/progression/matrix/*.json` (`matrix_pages.py`) | Player features, acts, uses and related mods. The reference edition also shows technical dependencies, gaps and excluded content |
| Exile Core `data/exile_core/exile/*` | Skills (bonuses, unlocks, perk constellations, XP sources), perks, feats, backgrounds, foods (calories), kitchen recipes, alchemy effects, ingredients (cauldron map paths), finishes, machine XP |
| Exile Frontier `exile/bestiary`, `exile/foundry_spawns`, `residents`, `worldgen/biome` | Bosses and mobs (lore, behaviour, bestiary tiers, weaknesses), Foundry spawns, town folk (arrival, shop, quotes), biomes (climate, colours) |
| `datapacks/exile-ores/.../ore_table.json` | Ore heights, vein sizes and acts |
| Design document export, `tools/encyclopedia/src/*.md` (shared with the Compendium) | Reference tables and guide sections, plus element data for both builds |
| Progression ledger, `docs/progression/ledger/*.csv` (+ Core's expanded `exile/progression/*.json`, `datapacks/exile-progression`) | Act, gate, change, station, skill and level for every id; pages for third-party items, mobs, structures and mechanics; glob rows as Set pages with their members; family notes and design calls as guides. Rows whose change is cut, hide or merge, and ids in `c:hidden_from_recipe_viewers`, get no page: the reference build lists them on "Removed content" with their replacement |
| `pack/mods/*.pw.toml` | A page per third-party mod in the manifest |
| `wiki.json` → `art` | Approved concept art from the Art Gallery, shown in infoboxes |
| `wiki.json` → `iconless` | Pages left without an icon on purpose, each with why (air, technical entities and projectiles, banners drawn from their patterns, Twilight Forest's unfinished plateau boss); they stay out of "Pages without a sprite", which should hold nothing else after a build with the jars (#311) |
| `wiki.json` → `game_item_art` | Items that follow in-game art. For matching IDs, Core’s always-on resource packs (last wins) take precedence over repository assets, jars and finally the art archive. Models and textures resolve separately. ChemLib ingots and nuggets use the element’s tint. |
| `wiki.json` → `art_packs` (`tools/wiki/art/pixellab-art.zip`) | The art pipeline's finished PixelLab art (fg27-art `out/S5`, `out/S4/*/assets`, resource-pack layout). It replaces placeholder models and textures except for the selected game items above. Refresh with `python3 tools/wiki/sync_art.py` on the Mac (reads `~/Documents/Projects/fg27-art/out`, writes the zip only when the art changed), then commit |
| Minecraft 1.21.1 client jar and the pack's mod jars (`fetch_jars.py` → `tools/wiki/.jars`, gitignored), and the jars they bundle (`META-INF/jarjar`) | Vanilla and third-party names, models and textures, so every item, block and mob shows its real sprite; fluid tags (`c:crude_oil` draws a member fluid); which mods are installed; ChemLib's `data/chemlib/elements.json` (atomic numbers, symbols, colours) for the Chemist's Chart |
| `tools/wiki/portraits/<ns>/<entity>.png` | A picture of a mob or boss drawn by code (a render, an in-game shot): its icon, ahead of anything guessed. Dropping a file in is enough. The Foundry Keeper, Tolling Ring and Loose Bell come from the art pipeline's previews (fg27-art `out/05b/preview/*_three_quarter.png`, cut to 128 px on a clear background) |
| `wiki.json` → `looks` | How a code-drawn entity looks in game when it has no model or portrait: `{like: <vanilla mob>, texture?}` draws a vanilla Bedrock model with a texture (Twilight Forest's boar is a pig with `wildboar.png`), `{item: id}` an item's sprite (projectiles, the Gale Orrery's clock), `{texture: key}` a flat texture, `{face: key}` a skin's face, `{entity: key}` an entity texture as mob pages draw one, `{as: id}` another page's icon (a backpack tier drawn as the backpack page). Also fixes ledger ids that name a vanilla thing loosely (`minecraft:scute`). Keep it in step with the mods' renderers |

Mobs with no model, portrait or look show their spawn egg, as the inventory does.

With the mod jars read, two more kinds of ledger row get no page and are listed on "Removed content": **not in pack** (a third-party namespace no installed jar has, e.g. Create Aeronautics after #203) and **not an item** (a third-party id with no item model, block model or blockstate: a lang string, loot table or misspelt id). Optional tag entries (`"required": false`) that name an unregistered item are skipped, so placeholder ids such as `exile_core:cordage` make no page.

With the ledger present, only progression content gets a page: a third-party item, block, mob or food needs a ledger row (Exile mods and design content always count). Variants of one thing share a page with a Variants table: ids that differ by variant words (colours, woods, orientations, states), by one material or family word across four or more siblings (`budding_<ore>`), or that share their first two words across four or more ids. Material forms (ingots, dusts, ores) keep their own pages.

Every form of one material (ore, deepslate ore, raw, raw block, crushed, dust, small dust, clump, gem, ingot, nugget, plate, sheet, block, molten bucket), from every mod, shares the material's page, with a Forms table; recipe slots keep each form's own name and sprite.

In the reference build a page made from data merges with a design-document row of the same name (case, "the" and apostrophes ignored), so a boss that exists in code keeps its design notes.

## Build

```
python3 tools/wiki/build.py            # writes the static site to tools/wiki/dist/ and a data snapshot to .cache/
python3 tools/wiki/build.py --check    # report only
python3 tools/wiki/build.py --reference --out /tmp/wiki-ref   # the reference build: with standalone perk and feat pages
python3 tools/wiki/sitegen.py          # re-render the pages from .cache/ without reading the jars (seconds, after icons are cached)
python3 tools/wiki/check_links.py      # every local href and src in dist/ resolves (CI runs it)
python3 tools/wiki/fetch_jars.py       # client + mod jars into tools/wiki/.jars (build.py reads that folder by default)
python3 tools/wiki/fetch_jars.py --bedrock   # only Mojang's Bedrock mob models, for a build whose --jars is pack-run's mods
python3 tools/wiki/build.py --vanilla ~/path/to/client.jar --jars ~/path/to/mods   # or point at jars you already have
python3 tools/wiki/build.py --ledger-root ../other-checkout   # read the ledger (and exile-progression data pack) from another checkout, e.g. an unmerged branch
```

Python 3.12+, no packages. `dist/` and `.cache/` are gitignored.

**Two Builds.** The player wiki publishes each skill at `skill-<slug>.html`. Link to it with `[[skill:construction|Construction]]`. The level table combines fixed unlocks and perk choices, using branch order and explicit prerequisites from the game. Standalone perks, feats, technical gates and machine XP stay in `--reference`.

**Output.** `dist/<slug>.html` for every page and guide, `cat-<slug>.html` per category, `index.html`, `all.html`, `search.html`, `random.html`, `404.html`; `icons/<hash>.png`; `art/`; `wiki.css` and `wiki.js` (from `web/`); `search.json`, the search index, fetched only when someone first searches; `makeup.json`. A page view loads its HTML (median about 8 KB), the shared CSS and JS, and the icons it shows, lazily. Old links (`index.html#slug`) redirect to `slug.html`.

**Modules.** `build.py` gathers the data; `sitegen.py` writes the site; `views.py` (the `Site` indexes and page pieces: links, slots, recipe and drop tables, infobox, listings) and `layout.py` (the page shell, rail and each view) make the HTML; `chart.py` the Chemist's Chart; `matrix_pages.py` the matrix sections; `icons.py` draws every sprite to PNG in pure Python (flat items, layered items, isometric cubes, model quads, skin faces; portraits pass through). Icons are drawn in parallel and cached in `.cache/icons/` under a hash of the spec and its textures, so a rebuild draws only what changed (CI caches that folder); a first build draws about 17,000 in two minutes. `web/wiki.js` is the one script: theme, menu, search, cycling tag slots, act filters, the chart's card and the main page's decoration. Pages work without it.

The wiki's periodic table is the design's **Chemist's Chart** (`periodic-table.html`, drawn by `chart.py` as an SVG) as a star chart: the fallen star at the centre, acts as rings going outward (the act an element can first be isolated in), families as sectors (`elements.py` → `family`: life, earth and salts, working metals, precious and heavy, Starfall). It holds only the elements the pack uses: the ones the ledger names (`chemlib:<element>` and its forms, with the ledger's act) and the ones some item's makeup holds (drawn dashed when no ledger row isolates them yet, at the act of the first item that holds them), plus the six Starfall elements from the design doc (`design.md` → Chemistry and alchemy, `materials.md` → Fantasy elements). An element with no page links the material it comes from (`wiki.json` → `chart_sources`). `elements.py` also keeps the standard 18-column positions (`python3 tools/wiki/elements.py` self-checks both).

### Item Elements

The player edition reads the same resources as `MakeupData.loadBuiltIn` in Exile Core.
`assets/exile_core/makeup.json` supplies each item's elements, minerals and formulas.
`data/exile_core/exile/makeup/compounds.json` adds elements from compound parts, largest first.
Ties keep the file order. Each symbol appears once. The item page, chart examples and exported
rows use that order. An item with no element data keeps its recipes and has no Elements row.

Use `--reference` to review the solver's proposed rows. Use `--makeup-out` to regenerate
the game data when working on chemistry. That command also updates the compound data.
Fetch the pack jars before generating those files. The solver in `makeup.py` reads
`tools/wiki/makeup.json`, the pack recipes, breakdowns and tags. A weak rule only fills
a gap. Put an exception in `fixed`. Check the solver with `python3 tools/wiki/makeup.py`
and compare generated rows with the game resources before accepting a data change.

## Publish

**Website.** `.github/workflows/wiki.yml` rebuilds the wiki on every push to `main` (or `user/Ian`) that touches content and deploys it to GitHub Pages at https://cybersicilian.github.io/exilecraft/ (Pages turned on 2026-11-29; one-time setup: repo Settings → Pages → Source: GitHub Actions; Settings → Environments → github-pages must allow the `main` branch). All links and data paths are relative, so the subpath works. For a custom domain, set the repository variable `WIKI_DOMAIN` (e.g. `starfall.iancaltabiano.com`), add a DNS `CNAME` record pointing at `cybersicilian.github.io`, and enter the domain under Settings → Pages.

**Artifact.** No longer: the site is thousands of files, past the Artifact host's 255-file limit. GitHub Pages is the published copy.

## Refresh the design document first

The reference build’s design tables come from `tools/encyclopedia/src/`. Refresh it as the Compendium's README says (Claude Docs `export` per tab), then rebuild both.

## Adding a source

- A new design-doc table: add `{file, heading, type, title}` to `wiki.json` → `tables` (`sub` sets a subtype, `drop` hides columns, `act` sets a fixed act).
- Follow [Player Copy](#player-copy) for new guides. Slugs must be plain `a-z0-9-`.
- A new Exile data folder: add a reader in `build.py` next to `read_food`/`read_frontier`.
- A new mod namespace: add it to `wiki.json` → `mods`.
- A hand-made group (e.g. Coins: one coin per metal plus its placed pile): add `{title, kind, ids: [globs], order: [words], about_heading, about}` to `wiki.json` → `families`.

## Gotchas

- Slugs come from page titles; a clash appends the mod's short name. A slug that would take one of the site's own file names (`index`, `all`, `search`, `random`, `404`) gets `-page`. Prebuilt HTML in the data links as `#slug`; `views.Site.fix_links` rewrites those to `slug.html`.
- Icons are rendered, not screenshotted: `models.py` projects Java model elements and GeckoLib/Bedrock geometry the way the inventory draws a block (pitch 30, yaw 225) into textured quads, and `icons.py` rasterises them to PNG at build time. Full cubes use a cheaper three-texture cube. Vanilla mobs use Mojang's Bedrock geometry (`fetch_jars.py` fetches it); mobs with neither show their texture's face.
- In-game text: tooltips, Create ponder steps and advancements from every lang file become "In-game description", "How it works" and "Advancements" sections.
- Locally, `fetch_jars.py` needs Mojang, Modrinth and forgecdn; the cloud sandbox can't reach them. A zip of the jars' assets in `tools/wiki/.jars` works too (read like a jar).
- Animated textures show their first frame.
