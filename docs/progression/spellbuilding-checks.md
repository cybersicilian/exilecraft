# Spellbuilding Checks

Use this page to verify the path from raw materials to a saved, playable spell. The [player guide](../../tools/wiki/player/guide-spellbuilding.md) covers books, parchment, tomes and circles. [Glyph Recipes](../../tools/wiki/player/guide-glyph-recipes.md) and [Wands, Staves and Decks](../../tools/wiki/player/guide-wand-decks.md) include tables and cutting patterns generated when the wiki builds. [Spellcraft](spellcraft.md) contains design proposals as well as implemented features.

## Acceptance Criteria

1. In survival, make a book, copy a spell, close and reload, and use both the original and the copy. A valid two-card group fires two spells and debits one shared Resonance balance.
2. Only cards that play successfully can lose charges. A refused circle leaves the next card in place. An empty charge or a failed carrier cannot launch a free follow-up. Saving, loading and editing preserve the other cards.
3. Each guide is searchable, links to the others and fits a narrow screen. The ingredient lists, school restrictions, upgrade conditions and patterns match the active pack.

## Where a Spell Changes Hands

Java paths below are relative to the package roots in `libs/exile-rules`, `mods/exile-core` or `mods/exile-tinkers`.

| Boundary | Source of Truth | What to Check |
| --- | --- | --- |
| Book and parchment | Core `exile/stations`, `exile/station_ladders/arcana.json`, `crafting/TrayWork`, Ars recipes and `exile/sky_workings` | Check the station assignment and number of distinct stacks. A book upgrade must keep its saved spells. Check night separately. |
| Glyph selection | `datapacks/exile-progression/data/*/recipe`, `compat/ars/GlyphPrices`, `mixin/compat/ars/ScribeActMixin` | Inspect the loaded recipe and its inputs. Zero XP is intentional. The price at selection is 3, 5 or 10 Resonance according to tier. |
| School and circle | `exile_core/exile/spellcraft/glyph_schools`, `GlyphSchools`, `Circles`, `CircleGate` | The highest tier sets a sentence's base of 1, 3 or 5. Every pair of augments adds one. The named spell uses rarity and level. School and book tier govern copying. Channeling governs personal casting. |
| Vessel | Tinkers `vessel/Vessels`, `vessel/VesselStats`, `act0/knapping`, `assembly/ToolPlans` | Cut the three real parts. Check focus capacity, draw and schools, then shaft delay and spread and binding recharge and burn. A staff doubles capacity. |
| Editing | Core `spellcraft/deck/DeckLaying`, `DeckWorktop`, `Tomes`, `LogicCardWritingGameTest` | Check inventory distance, worktop hit location, school, capacity, act, last card removal and cursor reset. Unravelling a held vessel is destructive. Use a disposable duplicate for that test. |
| Draw and execution | Rules `Deck`, `Shot`, `Circles`, Core `DeckRuntime`, `CastCards`, `Logic`, `Follows` | Price the circle for the whole draw. Select a branch or target before charging a card. Count a successful instant spell even if it launches no projectile. |
| Spell adapters | `ArsCards`, `ArsSpellcraft`, `IronsCards`, `IronsTomes`, `StandIn` | Both casting orders must spend from one balance in the same tick. Book lookup checks main hand, offhand and worn slot. Test with an empty equipment slot. |
| Player reference | `tools/wiki/player`, `tools/wiki/player_tables.py`, `tools/wiki/wiki.json`, `docs/progression/ledger/{ars,gear}.csv` | Keep player instructions separate from proposals. Check links on the rendered pages. A name can resolve to an unrelated skill or perk. |

### Charges and Delayed Spells

The ordered stacks live in the vessel's container component. The deck state stores cursor, cycle and seed. A draw creates a temporary `CastCards` with a physical slot for each payload. Identity matters. Two equal scrolls in different slots each pay. An Echo, Divide, Repeat or Reprise reusing the same payload shares its charge for that draw. Resonance is still due for every successful play.

A delayed found scroll is checked against its current slot and charge balance when it fires. Taking it out must not restore it later. Changing the charge count alone does not make it a different spell. The tracking lasts only for this draw, including its delayed work. There is no extra save field.

The circle check sees the entire expression, including an unchosen branch. An over-limit draw restores the cursor and uses no cooldown. A permitted draw can advance even if a spell then fails. A timer requires a successful carrier. A projectile gives its follow-up an origin in flight. A successful instant carrier uses the sight line. For delayed assertions, wait through the scheduled beat and check the world, mana and saved cards again. The immediate return value alone cannot prove the follow-up.

## Repeatable Checks

Run from the repository root. Keep the checkout's build queue, the shared game slot and the user's hold switch. Use a fresh test world. Never aim GameTests at an existing player's save. Record the commit, pack hashes, loaded mods, data packs and skipped tests alongside the result.

### Rules, Data and Wiki

```sh
python3 -B -m unittest discover -s tools/wiki -p 'test_*.py'
python3 -B tools/gui/spellbook_tabs.py --check
python3 -B tools/progression/test_focus_routes.py
python3 -B tools/progression/test_glyph_routes.py
python3 -B tools/progression/build.py --check
python3 -B tools/wiki/build.py --vanilla "$VANILLA_JAR" --jars "$MOD_DIR" --out "$WIKI_OUT"
python3 -B tools/wiki/check_links.py "$WIKI_OUT"
```

Use the matching 1.21.1 client jar, a directory of pinned mod jars and a **disposable** output directory. The renderer replaces that directory. Use the repository's ordinary wiki cache or an isolated copy. On this Mac, wrap large disposable checks with `~/.local/bin/agent-check --`. Check any pre-existing generator drift separately. Do not overwrite unrelated ledger families.

With a requested build, the pure rules suite is `tools/game-slot/build.py :exile-rules:test --tests 'com.cybersicilian.exile.rules.spellcraft.*'`. For an authorized game run, follow [the shared-slot instructions](../../AGENTS.md) and use `:exile-core:runGameTestServer -PwithMagic` and `:exile-tinkers:runGameTestServer` in sequence. Inspect the log for the actual mod list and executed methods. Several checks return success early when optional mods are absent. The Core dev run does not load the complete progression pack.

The focus check uses the local content index (by default `pack-run/content-index`, or pass `--index`). It checks every progression glyph, the retired ingredients, school tags, the seven contingency overrides and the pack index. The wiki test checks the same tiers against the reference. Rewind, Reset and Wololo have no `glyph_` prefix. Use the ledger and actual output ID.

### Server Coverage

| Check | Observable Result |
| --- | --- |
| `ArcanaStudyGameTest`, `aScribedParchmentSurvivesSavingAndCasts` | A bare bench has four places. A dedicated study opens six. A new scribe can copy a circle-five Lightning spell. Projectile and Harm survive an item save and load and the parchment casts. |
| `arsCirclesAndATwinWand`, `aParchmentOnATomePageCasts` | Lightning fails at Channeling 1. Both Harm bolts fire together. A page casts from a held tome with no worn book, and a page above the limit is refused. |
| `aTouchCardNeedsARealTarget` | With nothing in reach, Touch spends nothing. With a creature, Touch → Harm deals damage. With a wall, Touch → Conjure Magelight places a light on the near face. The wand reports one successful spell even though there is no projectile. |
| `aRemovedPageLeavesTheOrdinarySpellInPlace` | Put an ordinary Iron’s spell in slot zero before adding a card. Taking out the card leaves one spell and no placeholder. The slot can be reused. |
| `DeckWorktopGameTest`, `LogicCardWritingGameTest`, `VesselGameTest` | A full vessel, later act or incompatible school leaves the offered card alone. An empty hand recovers the last card. Check the real parts as well as the test wand. |
| `onlyTheChosenBranchPays`, `noManaSpendsNoCardOrPage`, `anEchoSharesTheLastCharge` | Only one of two equal branch scrolls changes. No target and no mana preserve charges. The last charge can power a copied payload in that draw only. |
| `aSpentCarrierCannotStartATimer`, `aTimerUsesOnlyItsLiveSlot`, `repeatRequiresASuccessfulFirstPlay` | Compare mana before and after the beat. Check successful, failed and edited decks. A removed scroll never returns. |
| `fanTurnsTheBoltsAndRestoresAim`, `mixedDecksShareOneBalance`, `arsChargedCardAmplifiesForFree` | Two directions separate and the caster's aim is restored. With only enough mana for either spell, the first succeeds and the second fails in both orders. A charged cast still pays for its base spell. |

### Scribing by Act

A historical supplied-item server run covered 118 cases. Twelve receipts contain the retired Create Attribute Filter. Those no longer describe the active recipes after [#3851](https://github.com/cybersicilian/exilecraft/issues/3851). Require a fresh gathering-to-learning record for all 118 cases in the paired Survival world. The tables used 399 units across 170 distinct item IDs. Players learned 113 new words and scribed copies of the five starters. Fees were 3, 5 and 10 Resonance for tiers I, II and III.

Use [Glyph Recipes](../../tools/wiki/player/guide-glyph-recipes.md) for the player lookup. [Scribing receipts](glyph-scribing.txt) record the item IDs used for each slot in a focused NeoForge server run. Repeated IDs mean separate units. Each tag needs one available choice. For example, Lightning can use a Lightning Bottle without drawing on the optional dust entry in the shared school tag.

| Act | Glyphs | What Determines the Earliest Route |
| --- | ---: | --- |
| 3 | 54 | Novice book. For Conjure Magelight, harvest an open Sunwort in full sun and bring a lantern. Prestidigitation uses Mana Powder and a Firework Star. |
| 4 | 1 | Ignite adds the Fire reagent to flint, coal or charcoal and Cinder Flour. |
| 5 | 35 | Mage’s book. Feed takes a Cabbage Leaf, Kelp Roll, Sweet Roll and Earth Essence. |
| 6 | 2 | Sense Magic needs a Spell Sensor and an Eldritch reagent. Propagate Plane needs a Diamond Block. |
| 7 | 1 | Conjure Water needs Certus Quartz Crystal. |
| 8 | 25 | The Archmage book opens Tier III. Access Ender Inventory also needs an Ender Chest. |

Run `python3 -B tools/progression/test_glyph_routes.py` against the current content index. Use `--log` on a new receipt set to match the items actually consumed. The old log is a negative control. This checks all 399 ingredient slots after pack rewrites, prerequisite glyphs, pool catalysts, fees, distinct formulas and ledger Acts. A material floor uses the earliest eligible tag member. Check for world or loot sources before assigning a machine recipe as the only route. The Wither drops a Nether Star before the star can be farmed.

For the **isolated fixture only**, use an empty world inside the world border. Give each survival tester the target Act advancement. Try the same glyph with base and trained Arcana. Select the actual loaded recipe on a Scribe’s Table, check the Resonance deduction and unchanged XP, and drop one matching item per slot. Wait for the table to clear and emit exactly one glyph. Use each unfamiliar glyph and verify it is consumed and learned. Initialize the five starter words from the Ars registry. Verify their outputs without consuming a duplicate. Check the same Act before dropping items, on output and after learning.

The isolated run used 41 mods, NeoForge 21.1.267 and Ars Nouveau 5.13.5. It loaded the progression recipes, current metal forms and Frontier Act roots with manual-only advancement criteria and substitute icons for absent Frontier blocks. This prevents automatic advancement when prerequisite nodes are missing. Glass around the drop area keeps loose items within pickup distance. The empty world omitted unrelated terrain and equipment effects. The fixture supplied registered items and called the table selection method directly. Survival gathering, earlier-Act refusal, book UI and paired release testing remain separate checks.

### Paired Survival Evidence

Gather each ingredient through an available route at its earliest act. Include the Novice book, Scribe’s Table, station expansion, saved pages and both upgrades. Verify Rare Ink for the Mage’s book at Arcana 1 in Act 5. Repeat at 99 with the same supplies. Use the actual selection screen with a second player observing. Record the recipe, all stacks, act, school, skill, affordability refusal, fee, single output, learned word and persistence after reconnect. Verify the five starters separately. No grants or direct table calls count toward this check.

The twelve stale recipes need **Create Filter** (`create:filter`). Revisit Random, Self, Not Self, Animal, Entity, Is Baby, Is Mature, Living, Living Not Monster, Living Not Player, Monster and Player. Keep the actual active recipe ID and the selected ingredients with each record. Substituting a new string in the historical receipts cannot establish that a player obtained or used it.

### Reference Run for #3843

An isolated NeoForge 21.1.267 GameTest server ran the spell and vessel sources over copied Nightly .9 jars. The relevant pins were Ars Nouveau 5.13.5, Iron’s Spells ’n Spellbooks 3.16.4, Not Enough Glyphs 4.6.4 and Ars Additions 21.3.0. The test pack explicitly registered the progression recipe overrides, 242 recipe rule files, focus tags, school mappings and tier settings. A normal GameTest launch can load the provider defaults. Check the active data before drawing conclusions about the pack.

The focused run passed 66 checks, comprising 49 repository methods, one mod-presence check and 16 supplemental server checks. The latter exercised the loaded recipes, real table and bench, test player, casting validators and saved item data. They are observations from that run. The tables above name the permanent regression tests. The separate spellcraft rules suite passed 55 tests.

| What to Recheck | Expected Observation |
| --- | --- |
| Registry and scribing | Exactly 118 active glyph recipes. All inputs resolve. No XP. Tier I, II and III have 55, 39 and 24 entries and cost 3, 5 and 10 Resonance. After a refused selection at zero, Magelight costs 10 → 7. See Scribing by Act for the current Magelight ingredients. |
| Books and study | With a five-block-square interior, three high, the dedicated study has six places. Novice takes two strokes and Mage’s takes three. The nine-place Archmage upgrade takes two at night. The saved spell survives the upgrades. |
| Starter spell and control | A copied Harm Bolt in a Starglass wand with Twin Cast and a second copy produces two projectiles, one completed cycle and 100 → 50 Resonance. This historical three-slot fixture supplied Act 3. Check a newly laid pair with power 3 and a valid player separately. |
| Targeting and validation | Touch → Conjure Magelight places a level 14 light for 30 before modifiers. A loose Harm can pass the editor validator but fails the casting validator. Projectile → Amplify → Harm fails the editor validator. Check the order in the editor as well as the resulting cast. |

For a new pin, inspect each loaded `GlyphRecipe` with its `Glyph.spellPart`. Read the configured tier, casting cost, enabled state and compatible augments. Match the editor’s roles in `SpellReading`. Check `IFilter` before `AbstractEffect` because filters inherit from effects. The 118 learnable glyphs split into 12 forms, 16 filters, 77 other effects and 13 augments. Match the registry name against `GlyphSchools` and the output item against the ledger, then update `tools/wiki/player/glyphs.json`. The recipe table reads ingredients from the pack. The role, short explanation, display name and base cost are reviewed reference values. Confirm them against the pinned game before publishing. The add-on reports missing augment descriptions for Arc Projectile, Homing Projectile and the two light filters. Check their behavior and player instructions separately from these log messages.

### Check the Spell Editor

The pinned Ars Nouveau 5.13.5 screen translates the paper before drawing. Its widgets and pointer still use screen coordinates. The client entry `ars.client.SpellBookMixin` in `exile_core.compat.mixins.json` runs only when `CompatMixinPlugin` finds Ars Nouveau. Recheck these hooks when changing the pin.

- Read `GuiSpellBook.getSpell()` and `currentCostCache` after `validate(ISpellValidator)`. This includes the book’s discounts. The recipe skips holes in the editing row. Keep that row intact when mapping the pointer to a step.
- `compat/client/SpellReading` uses the supplied recipe validator, the casting validator and `ArsCards.circle`. A suggested move must pass both validators. This checks the order. The server still decides whether the player can cast or copy the spell.
- `SpellPage` draws at the end of `drawBackgroundElements`, under the book controls and their tooltips. Check `SpellPageLayoutTest` for the translated page, a single occupied slot on the right, the binding, a middle gap, a shifted view and long recipes. The wiki test compares the editor’s action labels in `en_us.json` with every entry in `tools/wiki/player/glyphs.json`.
- The Ars buttons read `augmentDescriptions` directly. On opening a book, `SpellReading.completeHelp` fills missing entries only for unlocked glyphs with compatible augments and available translations. It leaves supplied entries alone. For a new pin, compare the actual map with `compatibleAugments` in an unlocked client. Check both the active tooltip and the shorter phrase on the page.

The development server reports 15 missing add-on registrations before any screen opens. Ten already have English strings in Not Enough Glyphs. Core supplies the other five in `assets/ars_nouveau/lang/en_us.json`. Test Arc Projectile with Extract, both light filters with Amplify and Dampen, and the speed, targeting and splitting augments on Arc and Homing Projectile. Preserve the server diagnostics when checking the client. The original registry check runs before client help is linked.

Check **Projectile → Filter: Dark → Amplify → Harm** with no cost modifiers. Expect Circle 1 and 45 Resonance. Hover over Amplify. The editor should attach it to the filter and say “Allow more light”. Move it after Harm and check for “Boost Harm”. A failed filter stops later steps and leaves earlier effects in place.

A test that grants every registered spell part may give 121 glyphs and 330 augment pairs. Match the palette to the server’s 118 scribing results and their 329 compatible pairs. The three extra registrations are Mark, Recall and Plow. They have no progression recipes. Check them against the cut rows in the ledger before counting a missing or unexpected glyph.

| In an Isolated Client | Pass Condition |
| --- | --- |
| Press **J**, open **Guides** and search for **Spellbuilding** in Magic and Alchemy. | The sixteen chapters open under The Ledger. Follow the [Spellforging checks](spellforging.md) for wards, echoes and pricing. Search the chapters for **Spell Order**. The first chapter follows the player’s assigned book, Use and slot keys. Run `python3 -B tools/guides/check_journal.py` to check section order and chapter links. |
| Open the book, resize it and visit the guide. Check the left edge with mouse and Tab. | Four gilt bookmarks open Ars Nouveau Guide, Spell Style, Familiars and Settings. Neither screen has a Discord or merchandise button, tooltip or focus stop. All ten numbered spell slots still work. |
| Hold a Novice Spell Book and press **C**. Select a spare slot. | **Build a Spell** suggests Projectile and Harm. The usual glyph buttons, spell slots and name field work. |
| With no discounts, choose Projectile, then Harm, then Amplify. Repeat with two Amplifies. | At Precision 45 the costs are 10, 25, 45 and 65 Resonance. Circle 1 becomes circle 2 on the second Amplify. A new character sees estimates. The Projectile step keeps the Harm example in sight. Self must never suggest Harm. A complete spell says that Create saves changes. Point at a short draft’s bottom glyph for the removal hint. The third step says **Boost Harm**. |
| Load Projectile → Amplify → Harm in a disposable fixture. Load a lone Harm separately. | The first draft suggests moving Amplify after Harm. The second asks for a form. With Ignite after the bad sequence, the one-line hint should identify steps 2 and 3. Remove the middle glyph and hover Harm. The empty cell has no step. Harm still highlights. Remove Harm, add Harm then Amplify and check the corrected order. |
| Name a working spell, choose **Create**, switch slots, close and reopen. | The spell keeps its name and order. The cost and circle match the selected slot. Hover a step of a long spell, including the first one across the binding. |
| Open a full Archmage catalogue. Page forward and back, search for Harm and change GUI scale. | Keep the order above Search while glyphs occupy the right page. Recover the full preview when the page clears. No glyph, slot, search box or tooltip should be covered. Check both native and scaled text. |
| Check the optional dependency boundary separately. | With no Ars Nouveau, the client mixin is skipped. A dedicated server never applies it. Check a copy with the same Core jar and without Ars Nouveau, Ars Additions or Not Enough Glyphs. Reach the title screen. In the live guide index, Spellbuilding and the Worn Notebook must be absent. Survivalist and the Bug Bible must remain available. |

### Check Logic Cards

Use an empty test world with matching Core and rules. Keep the game slot and build queue instructions above.

| Surface | What to Verify |
| --- | --- |
| Pure rules | `SpellComponentsTest` exercises the original wire order, nesting, wrap, slot use, act and circle gates, all eight stains, empty subjects, inversion and the three groups of eight. |
| Save and packet | `LogicComponentsGameTest` round-trips 336 settings through the data component and selection stream. Changed slot, size, card family, stale choice and missing station must fail. Both hands can write. |
| Aim and Seek | Point at a seedling, wheat and an unpowered plate. Check a waterlogged block, lava, a positive analog level and inert stone. At equal height, a (2,2) diagonal beats a (3,0) axial match. Include exactly 16 blocks and exclude 16.1. |
| Payment | `aSkippedWhenLeavesTheScrollAndFollowingDrawAlone` skips one scroll at no cost. A separate next draw still fires and charges only its own scroll. |
| Client | Use a Branch in the air near a bench. Choose When, then Ripe Crop. Read the updated stack in both inventories and reopen it. Verify Seek on a stack, inversion, Escape, Tab, arrows, Enter, count buttons and cancel. Move away from the bench and try again. |
| Target and spread | `guardedTouchRespectsTheNearerBlock` checks a sheep behind a log. Before breaking it the animal test fails. Touch takes the log first, then Cut shears the visible sheep. Touch opts out of shaft spread while Projectile retains it. |
| Field and circuit | `harvestingLeavesTheNextShootAlone` and `aSwitchThatIsAlreadyOnStaysOn` compare the second cast to the first and assert conservation of the bar. |
| Face models | `python3 tools/art/test_logic_card_faces.py` follows the enum order, the 192 overrides, all layers and both polarities of the help text. |
| In the field | On a Starglass wand put When Ripe Crop before Touch, Harvest and Item Pickup on one parchment. Cast on age-7 wheat and again on the shoot. Check age 1, one wheat collected and a single 25 Resonance debit in total. |

### Combined Pack and Client Acceptance

Use the same combined candidate on client and server. Keep a fresh profile, default bindings and a disposable duplicate of anything used for destructive checks. Record the screen, saved deck and Resonance before and after each step. This is the release check for [#3838](https://github.com/cybersicilian/exilecraft/issues/3838).

1. Check the progression pack is enabled. In an enclosed study put a lectern and a candle next to the Arcana Bench. With six places visible, lay the five stacks for the Novice Spell Book, then work the front edge twice. Test each book upgrade with a named spell already saved. Attempt Archmage by day, then at night with the same materials.
2. Check the key bindings on the actual client. Open a new book with **C**, create Projectile → Harm in an unused slot and cast once. Check **Z**, **X** and **V**. Select a new tier I glyph at the Scribe’s Table with less than 3 Resonance, then with enough. Complete the recipe, learn the result and reconnect. The word must stay learned.
3. Put a blank on the table, select a spell in the book and sneak-use the book on the table. At Arcana 1, copy a high-circle spell from an eligible book. Check that one blank becomes one matching parchment. Check a missing school separately. Personal Channeling still applies on cast. Carry a tome with nothing in the worn spellbook slot and cast its page.
4. Cut the Starglass focus, stick shaft and string binding. Assemble a wand. Compare both editing routes at the Arcana Bench. Inspect draw, schools, next card and stored charges on the client. Try a Fire scroll on Starglass, fill all three slots, and try editing a fourth card. Repeat with one eligible card outside inventory range.
5. On a fresh Starglass wand verify refusal of the simultaneous pair at 2 power. Fit an Adept Focus with at least 3 power and check Channeling. Compare two separate Harm Bolt parchments against Twin Cast → Harm Bolt → Harm Bolt. Save, quit and rejoin. Verify two sequential shots versus two simultaneous projectiles, the cursor, recharge and Resonance. Test a staff with an occupied offhand and again with a free hand.
6. With a spare found scroll, check one paid cast, an empty bar and a refill. Check the owner and a second player separately after learning the spell. A circle 3 scroll at 5/8 requires 225 mB. With insufficient fluid both the scroll and tank must be unchanged.
7. Search the wiki for **spellbuilding**, **glyph recipes** and **wand deck**. On desktop and a narrow screen, follow Magic → Spellbuilding → Glyph Recipes → Wands, Staves and Decks. Check the three diagrams, school list, card order and the warning before unravelling. Confirm Twin Cast links to the deck card.

When adding a glyph, check its actual item namespace, its supplying mod, the recipe ID and the enabled spell part separately. Not Enough Glyphs supplies multiple namespaces. Verify the loaded output, XP, tier, school, each ingredient tag and available substitutes. An item still registered by Minecraft can have no survival recipe in this pack. Check the progression ledger and the live crafting station before updating the guide.

## Rune Network Acceptance

Use the [eleven-Rune wheat harvester](../../tools/wiki/player/guide-spellbuilding.md#build-a-wheat-harvester) and [Rune Power and Materials](../../tools/wiki/player/guide-rune-power.md). Keep growth frozen only in the small placement and trigger fixture. Use normal ticks for farm economics and flower aging.

1. Reproduce the older ten-Rune layout with wheat beside the inward east Relay. It must fail. Check one missing support, a slab, water, a torch on an inner floor cell, wheat on the rim, an obstructed connection and a change just before a pending cast. Invalid construction must prevent the affected route from charging for a spell, harvesting, consuming inputs or registering work.
2. Widen the level floor. Put ripe wheat 2 m east of the inward east Relay and young wheat beside the crop. Put a straight Relay north of Join. Place the spell and then a Count beyond it. Use a binder on that Count with a Source Jar to the north. On stone the ten controls and one spell request 36 R from cold. Verify that a second owner or an empty Rune stops sharing. Check the per-inlet rate after reload.
3. Reset both counters with a Signal Torch and enable Fork’s 240-tick period. Verify one scan, a valid pair of arrivals, one 15 R harvest and one completed cast. Reconcile jar and Rune balances including listening. The next scan must leave unripe crops alone. Close the Switch, remove a Relay and rotate an inward arrow separately. Verify both outcomes of a Branch and a nested Repeat → Call → Return.
4. Replace the end Count with Gather, put the chest one position forward and one up, and move the jar to the side. Check existing loose items, new drops, partial capacity, a full chest, a retry, save and reload and final expiry. Empty chest slots once. Count the actual items on the ground and in the chest. Require zero duplication or unrelated pickups.
5. Compare every material to stone using one change at a time. Check the seven non-neutral identities under a Rune, under straight Relays and on a full perimeter. Include all eight optional aliases, absent mod, adjacent glyphs with no span, mixed span, same-affinity span, a 50/50 tie, thresholds at 50%, 75% and 100%, nested circles and a crossing inlay. Compare effective prices, interval, directional delay, queues, reach, accepted fluid and actual crop ages. Verify that moving the same inscription does not carry a floor bonus.
6. Test all ten standalone triggers. On stone, fresh Greater Bolt costs 45 R. Verify 46 R after automatic refill. Isolate it and observe 46 → 45 → 44 with two complete listening periods and no shots. At 44 check 1 missing, no firing, then recharge. Verify no phantom trigger on wake. Test a genuine activation from 45, a simultaneous linked arrival under cooldown, cancellation, a chunk boundary and a restart. Inspect Jade as owner, crouched owner, stranger and operator. Check the empty-hand fallback with Jade hidden and no repeated chat.
7. At 2000 × 1440 use the fixed camera at (1, 74, 4.25), yaw 180°, pitch 54°, daylight 1000 and clear weather. Label the old obstructed reference separately from the widened valid floor. Require the shader load and active renderer in logs. Check stone grain, no opaque squares, no flicker, legible glyphs and continuous nested rings across every link in both states. Record one uninterrupted clip from standing wheat through the sequential flares, actual crop removal and drops. Keep the original stills and full recording.

### Power, Recovery and Production

Record a wide shot of the whole water, wheel, pump, pool, storage and Rune route. Use intake totals and ending minus starting buffers for every transfer. Keep fluid receipts independent of placement and render checks.

- Run the seven generators at their gates. Check a wrong input, a missing environmental condition, maximum capacity, interrupted processing, restart, actual input loss and returned containers. Verify a natural strike, different moon phases, correct gear confirmation, empty Soul Phial and forged Cauldron. Exercise all inlet and output priorities with finite tanks. Compare simulation with execution and reject reverse flow, lower-priority push, double counting a controller, unsafe port changes or credit lost to a partly accepting sink.
- In the hybrid farm use Hydroangeas water separate from the wheel drive. Record renewable supply while the legitimately supplied altar stays untouched. Exhaust water, let buffers and ordinary reserves drain, and require the farm to harvest using measured LP with no manual switching. Restore water and require renewable priority to stop altar draw. Isolate every source separately and confirm a missed harvest followed by recovery without rewriting, switching the program or giving the Rune power by hand.
- Record blue and cyan cultivation, bone meal, net petal output, the apothecary and seed, bucket and Hydroangeas inventories. Follow the same marked flower under natural aging through decay, actual stock withdrawal, replacement, spreader binding and output. Cover a healthy flower, unrelated block, shortage, loss of water, full storage, failed binding, saved partial recipe and restart. Include the reserve cost and replenishment.
- Use 36 individually selectable 3×3 plots over 18×18 planted cells. Check all nine ripe, correct horizontal plane, 5 m reach, clear path, rotation among ready plots, no duplicated cast and 85 R base for Touch → Harvest → Area of Effect twice. Reject earlier act, missing glyph, insufficient Arcana or Channeling, foreign owner, missing owner and short reserve. Check replanting and every drop.
- Compare the timer baseline with the Ripe trigger on a surveyed Harvest page. For Ripe, remove all twelve field receivers, leave the inlets open and keep the kitchen controls. Verify unchanged charge, listening debt and transfer counters with eight ripe crops. Record the last growth tick, PlotChecks, PlotWakes, LastPlotReady, payment, replant and Gather delivery. Keep adjacent young plots untouched. Check natural growth and fertilizer, duplicate notifications, a shared ordinary input, three simultaneous completions, power loss, a full chest, owner absence and save/reload before and after collection. A second operator cannot rebind the plot. Verify one cast per observed maturity, no repeated charge on a protected crop and correct wake on recovery. Recheck single-plant Ripe and the existing Timer independently.
- Target 12 Harvest, 12 Gather and three independent sets of Feed, Relay, Fork, Count and Store. Census actual placed and active blocks, every circle and path material, listening time and cost by role. For three isolated Gourmaryllis, track servings, actual acceptances, digestion completions and interrupted portions separately. Test cold start, empty barrel, missed event, delivery blockage, pool full, reload, resumption and no duplicate food. Watch the smoking fan and heat source as well as wheel speed and stress.
- Record the effective crop pace (0.333), the crop band through time, natural random ticks at 3, plant light at least 9 and sky light at least 10. The candidate strip soil heights are 70/69/68/68/69/70 under glass at 81. Verify 12 banks, no ungated jar and no missed signal. Each 72,000 loaded ticks open the field for 1,200 ticks. Capture every distributor edge, not just clock settings. Record the target, all nine ripe ages at cast, all nine age-one replants, the paid cast, collection time, item type, recovered amount and poisonous potatoes. Check no duplicate target or non-local collection.
- Check a cold service inlet in both tick orders. Send the first delivery immediately after the distributor refills all five sockets. Count it once, including when Relay has yet to take its first receiving tick. Interrupt the next signal before delivery, restore the circuit and confirm no replay. The next fresh delivery must count once.
- Observe each sheltered fan lot of up to 16 potatoes through real smoking. Record start, finish, RPM, heat, amount entering and actual baked output. Enable each flower on paired 32-item trays. Capture first low, 100 more ticks of supply, closed inlet and quiescence. Leave refilling disabled during this interval. Confirm all 64 offer, acceptance, finish and Count edges per batch. Include the timing control without the final delay. Keep stock age under 180 min, log all losses, and compare before and after receipts to recorded events.
- Require repeated natural cycles at matching phases. Report gross output less listening, spells, feeding, processing and auxiliaries in R/min and R/h. Reconcile all inventories and opening and closing stores, including partly cooked food, flower mana and in-flight bursts. Record light, irrigation, climate, soil, nutrients, fire, fuel, work and every off-plot source. No accelerated ticks, operator refills or discounting starting stock. Withhold a sustainability claim until the full balance and input renewal hold.

## Flight, Vessel and Study Acceptance

1. Check Core, Tinkers, rules, key configuration and the matching client and server against the same frozen revision and package checksums. Verify F6 in world and Scholar in its screen. Keep real source, package and gameplay evidence separate. Count only GameTests that exercised the intended dependency paths.
2. Record the six previews first, then the same saved books in world. Use Dragonfly, Black Sun, Winter’s Return, Fireworks, Thunderloom and Will-o’-the-Wisp in that order. Log form, modifier set, inscription, full price, actual impact targets and ticks on both sides. Test distance changes, moving subjects, groups, cover, first impact, expiry and return. Compare lossless runic and Latin recall, clipboard error, corrupt input and incompatible glyphs with a preserved draft.
3. Vary form, then modifiers, then one appearance setting. Confirm a free preview and one real payment for a changed finish. Compare a missing ingredient, duplicate dye, unchanged finish, cancelled confirmation, stale page and reconnect. Compare cosmetic-only Resonance, power and damage to the same unadorned shot. Verify each successful write persists without a second charge.
4. Assemble a fresh wand in Survival. Test each fitting and verify actual material counts and displaced parts. Recut a tuned and carved piece. Try duplicate stones, overfull sockets and lifting the last part. Old vessels must still read correctly. Check independent slot, whole-draw power, complexity, channel, school, Resonance and individual progression gates at, below and above each limit. Include simultaneous and delayed cases, cancellation, failed targets, last charges, changes between scheduling and release and changed equipment between preview and confirmation.
5. Recall Dragonfly. Demonstrate inspection and preview with a basic focus, then Adept Focus and Adept Conduit. Verify the demand of 1 slot, 3 power, 9 complexity and 3 parallel channels. Confirm refusal without debit, cursor movement or cooldown. Fit the Mage Conduit and equip the same book. Verify exactly one cast, all pages on return and persistence. Capture before and after in both mouse and keyboard workflows.
6. In Survival at neutral modifiers verify actual paid outcomes, discovery keys, working logic, one owner commissioning per milestone and first success per circle. Check health changes, mature crops, real enemies and sustained defense. Reject fake players, creative mode, previews, failed effects, target dummies, passive devices, re-imports, duplicates across relog, cosmetic changes and pellet or echo multiplication. Compare cumulative progress to the unchanged curve at levels 13, 25 and 37. Measure actual modifiers and station gains separately from the neutral model.
