# Feedback is diegetic

One-mod rule (Ian, 2026-11-29): **no expository on-screen text; feedback is diegetic.** The world tells the player
what happened: sounds, particles, ghosts of what's needed, a small brass dial, block states, item wear. Detail goes in
the Ledger (key J) and in tooltips. Remove text, don't restyle it.
The one way to teach a process in words is a card standing in the world the first time (§ "How a process is taught").

## Never

- `player.displayClientMessage(..., true)` (the action bar) in any Exile mod. `python3 tools/pack-audit/action_bar.py`
  fails on it (and on title packets) outside its allow-list, in CI too (#518, #535).
- `sendSystemMessage` (chat) for game information. Commands answer through their `CommandSourceStack` (`sendSuccess`/`sendFailure`), and Exile Lens, a dev capture tool, is the exception; `action_bar.py` fails on `.sendSystemMessage(` in our mods too (#665). An invasion's herald is a horn and a smoke signal from the quarter it will come from, its end a cheer or a knell; a struck town's plea is a letter from its reeve.
- Words or numbers on the HUD. One exception, at Ian's request (2026-11-29: "a location tag at the top next to a compass bar"): Exile Wilderness's compass bar and the location tag under it (`client/CompassBar`, `docs/worldgen.md` "On screen"), The bar always shows, no compass needed (Ian, 2026-12-01: "always show it", "we don't need the compass at all"); the tag shows for a few seconds when you arrive somewhere new ("it should show briefly"), then fades.
- The hint journal at the left edge is another, at Ian's request (2026-12-16; § The hint journal).
- Levels and skill XP are the second exception (Ian, 2026-12-02: "We need banners for level ups, etc., clearer skill xp
  indicators"). A skill level, a mastered skill and a character level each show a short banner under the compass
  (`ledger/client/LevelBanner`; `BannerQueue` shows one at a time). The location tag is the same banner (Ian,
  2026-12-02: "Location banners should look like the level up banners, please. (and maybe we can animate that)"): both
  are drawn by `ui/client/dusk/DuskBanner`, which plays them in (the band unrolls, the emblem drops in, the letters settle
  from the middle out, a glint runs along the gilt), and a level banner keeps below a showing location banner. The skills you are training stand at the right
  edge with their name, level, bar and XP gained (`SkillRows`), gone when they go quiet.
- Vanilla's tutorial toasts: Exile Core sets the tutorial step to none on every start (`client/ExileClient.noTutorial`).
- Title cards (`ClientboundSetTitleTextPacket`): the cryopod wake is its fade, hiss and frost, and a landmark rings a low bell; names go to the Ledger (#247, #348).
- Action-bar text from any mod: Exile Core's client drops every overlay message (`mixin/ActionBarMixin`) and logs each distinct key once as `Dropped action-bar text: <key>` in `logs/latest.log`. Read that after a playthrough to find third-party messages that deserve a cue (#245).
- The Oritech fork reports through `rearth.oritech.util.Cues`, which calls this kit by reflection when Exile Core is loaded.

The audit's allow-list (in the script, each entry with its reason) has two deliberate matches: `ActionBarMixin`
intercepts and drops overlay messages, and the dev-only Exile Lens reports a missing tour in chat with
`displayClientMessage(..., false)`. Neither sends game feedback to the action bar.

### Third-party senders (#245)

`python3 tools/pack-audit/action_bar.py --third-party` lists the pack mods whose jars name an action-bar or title
call (a static scan: the call may be chat, or never reached in play). It reads only jars in the Gradle cache, i.e. the
mods our builds run with. On 2026-11-29 it found 17 of 32 cached pack mods: Apotheosis, Ars Nouveau, Create (46
classes: trains, logistics, schematics, glue, zapper), Create Enchantment Industry, EMI, Ender IO, First Aid, Immersive
Portals, Iron's Spells, Moonlight, Mantle, Tinkers, Neovitae, Patchouli, Sophisticated Backpacks and Core, and
Supplementaries. All of it is dropped on the client. Which of these carry information a player needs is for a
playthrough to say (grep `Dropped action-bar text` in `logs/latest.log`); those get a cue, the rest stay dropped.

## Icons before words

Ian, 2026-12-02: "Especially when looking at modifiers and attributes, favor iconography over text heavy designs."
It holds for every surface that may carry detail at all (the Ledger, tooltips, station and creation screens, the wiki).
How, as agents' defaults:

- An attribute, modifier, trait, flaw, cost or bonus is **its icon and its figure**; the name and the sentence wait on
  hover. A page never spells out what an icon with a number says ("+10 stamina, +5 carry" is two icons).
- **One icon per meaning, everywhere.** Use the icon the pack already has (vanilla's and Quark's attribute icons, the
  skill's, the perk's, the Tinkers modifier's) before drawing one; two meanings never share one.
- **Every skill, and each perk, level unlock, bonus and boon it gives, has an icon of its own** (Ian, 2026-12-02), drawn
  by `tools/skills/skill_icons.py` from a thing and up to two corner marks (`tools/skills/icons`). A new one gets a line
  in `tables/`; `--check` fails on one missing, shared or stale.
- Text stays where the words are the thing: names, letters, lore, the Systema, a rule with no shorter form.
- Every icon has a hover that names it, and colour is never its only tell.
- **On a tooltip** the line stays written as words (searches find it) and Exile Core's `ui/client/IconLine.swap` draws
  icons in its place; Alt names them. A figure sits on its icon or beside it; a rule no icon can say keeps its words.

Where the pack falls short today: [#1733](https://github.com/cybersicilian/exilecraft/issues/1733).

## The look of a screen (dusk)

Ian, 2026-12-02: "I'd like the UI to feel more RPG", and "a simpler; more aesthetic UI in general". His picks by question
card (mock-ups in `docs/media/gui/rpg/`): dusk panels, the crown HUD, rarity glow, item cards, dialogue with a portrait,
the boss bar and the name plate; then "nested tooltips, gear comparisons, all of that".

- **Dusk**: a flat dark warm panel, one thin gilt line, a small diamond at each corner, flat dark slots, cream text. No
  bevel, rivet, band or texture. The colours are `ui/client/dusk/Dusk.java` and nowhere else.
- **A screen in vanilla's greys needs nothing.** `DuskInk` re-inks the texture as it loads, whichever mod it is from, and
  `DuskText` lightens the labels written on it. Exceptions are data: `assets/exile_core/dusk.json` (`skip` a file that
  only looks grey, `force` one it misses, `dark` one already dark). Look at the whole pack offline with
  `tools/gui/DuskSheet.java`. A screen drawn in code uses `DuskArt` (panel, slot, bar, rule, diamond, spaced heading).
- **What is paper stays paper**: the Ledger, letters, registers, toasts. So do world boards and the lockpick.
- **The crown** (`hud/client/HudPlate`, grid `CrownLayout`, shapes `HudWing`): angular wings off the hotbar, flush,
  geometric and sleek (Ian, 2026-12-10). One 45-degree slant for every edge, one band height (5 rows, 1 apart), 1 px
  seams where pieces meet, a 1 px rim and a faint shadow instead of hard outlines. Each bar is a band whose tip is a
  cell solid in its colour with its glyph cut in dark; its empty track is its own colour in shadow. Health and mana are
  the upper bands, stamina and calories the lower, secondary readings above. On the level's spine across the hotbar
  stand the level hex, the meals and home multiplier triangles right of it (green above 1, red below) and the drafts
  diamond left of it, two bands tall. Each bar's name shows beside it the first time it appears and while Alt is held. One dark plate fills the whole crown, so
  no gap between pieces is dead space, in an ornate gilt frame resting on the hotbar: a filigree strip along its top,
  finials laid on the wings' slanted ends, a jewelled crest on the hex, the level spine border to border, and a raised
  framed block on each wing for its secondary bands, drawn with ChatGPT and fitted to the grid
  (`tools/gui/crown_frame/`, `tools/gui/crown_frame_fit.py`; a plain gilt frame stands in for missing art).
  Anything else (body figure, armour, air, adrenaline, continence) shows only while it matters, and
  a reading at its rest is off the screen. A boss has one long thin bar under its spaced name (`BossBars`).
- **Item cards** use the inventory’s flat Dusk panel and open diamond corners. The frame and heading carry the
  item’s rank, with one gem per step above common on a gilt rule below the full name. A common name alone needs
  no rule. `ItemRank` uses the game’s rarity or a finer one a mod adds with `ItemRank.add`. The same rank glows
  in the slot. `CardRule` reserves space in the tooltip layout so wrapped names, gear comparisons and nested
  hovers agree. Icon rows and folded prose share one Alt keycap. `CardInk` keeps custom dyes and hover links.
- **A card at rest has no sentences** (`CardFold`; Ian, 2026-12-02: "Tooltips are too verbose"): name, figures and icons
  show, and any line of prose, whichever mod wrote it, waits for Alt (`Prose` in exile-rules tells them apart; Shift and
  Control keep it too). Write the line for Alt short: one thing it does, its number, no list of cases. Keys and controls
  are a hover, not a printed line. A description, tooltip line or bestiary behaviour is at most 150 characters
  (`tools/lang/tip_length.py`; lines long before it came in are listed in `tip_length_known.json` until shortened;
  an Artefact's born line is held to it in `artefacts.py --check`).
- **Cards in cards** (`CardStack`): holding Alt shows a card's icons as words and keeps the card still; pointing at an
  underlined word opens its own card, and so on. A word joins by having a description line beside its name in its
  language file (`Glossary`), so a new modifier, effect, enchantment, attribute or spell gets one by being described.
- **Gear against gear** (`GearCompare`): pointing at gear you could wear or hold shows the piece it would replace beside
  it, and each shared figure's difference (▲ or ▼, coloured). It reads the cards' own lines; `GearCompare.add` says what
  is worn where for a new kind of slot. Attribute icons and their arrows on vanilla gear stay Quark's.
- **Dialogue** (`ui/client/dusk/TalkBox`): low over the hotbar, the speaker's portrait and name, the line, the answers
  numbered by the keys that give them. Use it for anyone who talks.

## A readout comes with its control

Ian, 2026-12-06: "I really would like more functional UIs in general." If a screen shows something the player would act
on, the act is one click from where it shows: a stalled machine's row opens its panel, a recipe becomes a plan. A
machine (formed, a station or a room) has a control part that stands as a plate in the world for a glance and opens a
Dusk panel (docs/multiblock-look-and-panels.md, #2552). A thing drawn on a Ledger page opens what makes it
(`LedgerRecipes.making`), and a place it names can carry the Works beam. Check a new screen against the audit table in
docs/multiblock-look-and-panels.md § The audit (#2554) and add its row.

## Plain words

Ian, 2026-12-02: "Slop everywhere in character creation and in the journal." It holds for every line a player reads on
the creation sheet and in the Ledger (skills, Diary, bestiary, page labels). How, as agents' defaults:

- A line says what a thing is, does or needs, with its number. No aphorism, punchline or second sentence that turns the
  first around ("Its owner disagrees with taking it").
- No design notes: no act numbers, issue numbers, mod or config names, "in the pack", "vanilla", event or check names.
  The skill docs are written for agents; what the Ledger prints comes from `tools/skills/player_text.json`, and the
  skill generators stop on a design note.
- No design labels ("Verb:", "Price:"), and nothing said twice on one screen.
- Jokes stay where Ian asked for them: the discovery lines and joke perks of the niche skills.

## Use the cue kit (`exile_core/cue/Cue.java`)

| Call | When | What the player sees |
|---|---|---|
| `Cue.no(player, pos, Why)` | it won't, and why | a dull "doesn't fit" knock (decorated pot), a puff of dust and the reason's brass mark (`cue/Why`: 14 reasons, docs/diegetic-tells.md); the first time a player meets a mark its two-word name shows under it. A bare `Cue.no` is deprecated and `tools/cue/check_bare_refusals.py` fails on one |
| `Cue.no(player, Why)` | an item used in the air won't | the same, at the player's hands |
| `Cue.no(player, pos, Why, stacks...)` | it won't, and these would answer it | the mark with a ghost of each beside it (the right tool for `WRONG_TOOL`) |
| `Cue.want(player, pos, stacks...)` | it won't, and needs something | the knock, the `MISSING` mark and a ghost of each needed item in turn |
| `Cue.show(player, pos, stacks...)` | what this is set to make | the ghost without the knock (a clay form, a dish) |
| `Cue.glance(player, pos, Gauge, share, holds...)` | how far along | a brass dial over the block, filled to `share`, tinted by `Gauge` (HEAT, FILL, FUEL, WATER, PROGRESS...), the held item in its face |
| `Cue.mark(player, pos)` | point at a spot | a silent dust puff (a kiln's unlined side, the cold hearth under a crucible) |
| `Cue.done(level, pos)` / `Cue.took` / `Cue.burst` | it worked | shared sounds and motes for everyone near |
| `Cue.made(level, pos, pieces, made)` / `Cue.made(level, pos, made)` | a station made something | the pieces lift from where they lay and gather over the block, then what they made pops up there, turns once and is gone (several burst outward), for everyone near. With no pieces (inputs from crates or storage) only the popup shows. Fletching table, grindstone, workshop table, appliances, Cook's Table; the stump has its own (`StumpRenderer`) |
| `Worktop.preview(level, pos, stack)` | what a worktop would make | it floats over the block, turned to whoever looks, until the set changes (the fletching table's arrow) |
| `Cue.stirred(level, pos)` | a vessel was stirred | a paddle-through-water slosh and splashes over it, for everyone near |
| `Cue.spent(player)` | out of calories | the calorie bar shudders |
| `Cue.of(tag)` | a ghost of "anything in this tag" | up to eight tag members, cycling |

Refusals and glances go only to the acting player; successes are heard by all nearby.

## Words that belong to the world (`exile_core/cue/Words.java`, also `Cue.say` / `Cue.read`)

| Call | When | What the player sees |
|---|---|---|
| `Cue.say(speaker, line)` | someone speaks (townsfolk, captives, pilgrims, a relic read aloud) | a dusk bubble (cream words on a dark panel) over the speaker's head for everyone within 16 blocks, a murmur (or the sound passed as its voice, for a machine); it follows them and fades |
| `Cue.read(player, lines)` | the player reads a document (Town Ledger, reeve's board, census, a calling's list) | a parchment page opens (vanilla book view), laid out into pages |
| `Words.letter(player, title, from, body)` | news from elsewhere (an outpost's upkeep) | a sealed letter in the pack, with a rustle |
| `Cue.no(player, entity)` | a creature won't (turns away, refuses service) | the knock and dust at its head |

Bubbles are dialogue only, never figures or instructions; lists and figures go on a page. A merchant naming a price
is dialogue (the market stall's quote, #1112); a table of prices is a page.

## Choosing from many things: a board in the world (`exile_core/ui/client/board`)

Ian, 2026-12-02, on the recipe cards' and stockpile's boxes: "these menus look like shit and don't feel like diegetic
designs". A list to pick from stands on its block instead of opening a screen.

- `WorldBoard` is one block square: six by five places, scrolled by the wheel (`BoardGrid` in exile-rules). Extend it,
  say what hangs on it and what a pick does, and call `WorldBoards.open`; it stands up on the far side of the block,
  or hangs on the near side when something is on top.
- Point with the crosshair; use picks, sneaking for the larger amount; a hit, using the block again, walking off or
  turning away folds it. You can keep working the block meanwhile.
- No instructions on it. What can be had is lit, the rest is in shade; the name of what you point at is written on the
  board, and nothing is drawn on the HUD.
- **Search on the plate** (Ian, 2026-12-02: "we need a search bar"): use the board's head plate (the rack shows a lens
  there) and type; the board keeps only what the words find as each letter goes down, by name or by id (a mod's name
  finds its things). Enter keeps the search, Escape rubs it out, and so does a hit on the plate. The words are on the
  board, as on a sign: the pen (`BoardWriting`) opens no visible screen.
- **A slip beside it** ("preview recipes in a side panel"): while a card is pointed at, its recipe slip stands to the
  board's right (left when a wall is there): what goes in, in the recipe's own shape, each cell turning through the
  kinds it takes that are in reach, the missing ingredient in shade, and under the arrow what comes out, byproducts too.
  The server builds each card's slip with the card (`ui/board/BoardSide`), so stump, workshop and kitchen recipes all
  get one. A board gives one by overriding `WorldBoard.side`.
- **Everyone near sees it** ("this should show up to other players"): your client passes your board's face and where
  you are on it (the card you point at, the search, the slip) to the server, which passes them to every player within
  24 blocks (`ui/board/BoardRelay`, `ui/client/board/BoardMirrors`). They see it as you do, and it folds for them when
  you fold it or walk off. Only you can use it. Where you have your own board on the same block, you see yours.
- The two so far: `CardRack` (stump, benches, workshop tables, Cook's Table) and `TallyBoard` (a stockpile's corner
  post; others see its pictures and counts, not its fill box). Art: `tools/gui/world_boards.py`.

## How a process is taught: a card in the world, once

Ian, 2026-12-02: "For diegetic processes, you should show in game tooltips for the first time the player encounters
them", then "I'd like them to appear in space, actually" and "such spatial popups should be visible to everyone". A
diegetic process (a thing worked in the world with no screen to explain it: the stump and its cards, knapping, a bow
drill, a pit kiln, a cauldron's paddle, a stockpile's posts, a world board) teaches itself once, on a card standing by
the thing. It is the one place how-to words appear outside the Ledger.
Every card's steps, as the code runs them, and where each is still unclear: [processes.md](processes.md). On a
card, *use* is right-click and *hit* is left-click; a hammer blow on hammered work is either.

- **Data, not code**: a first-steps hint (`exile/hints/*.json`) with `"tooltip": true`. Its line is written into the
  Diary as always, and that once it also stands in the world (`hints/HintTip`, drawn by `hints/client/HintCards`).
- **Where it stands**: over the block it tells of, over a creature's head, or (a thing picked up or made, with no block
  of its own) where it first appears, before the learner a little right of the crosshair. Every card stays put in the
  world and never follows the view (Ian, 2026-12-04: "Tooltips aren't remaining anchored in space"); the learner's own
  card is stood before them again only once they walk more than 6 blocks off without reading it. It faces the viewer,
  keeps one size on screen like a tooltip, and shows through walls. Name at its head, the line under it, dusk ground,
  gilt frame, and a close prompt on the card nearest the crosshair.
- **Everyone near sees it** (within 24 blocks of the learner); someone else's floating card stands over their head.
- **How long**: about three words a second (5 to 22 s, `Hint.readingMillis`), counted only while the thing is in view
  and no screen is open; then it fades. One card per thing at a time.
- **Close a card** by aiming at the × in its upper-right corner and left-clicking. With chat open, click the ×
  with the cursor. You can also tap the How-to key to close the card marked `H close` nearest the crosshair.
  Other players keep their cards. Your Diary and hint journal keep the hint.
- **When it fires**: `look` (the crosshair first rests on the block within reach) for things met in the world, which
  covers ones the player made too; `place` and `pickup` and mods' own triggers otherwise. A trigger fired at a thing
  says where with `ExileHints.fire(player, trigger, state, pos)` or `fire(player, trigger, subject, HintTip.Where.of(...))`.
- **Scoped to a place** (#2780): a `look` or `place` hint matching `place:<name>` fires only where a mod's
  `HintPlaces` source names the block's spot, and its card stands by the place's anchor rather than the block looked
  at. A hub's lift is the first (`place:exile_command:hub_lift`, card by its pulley): one elevator of Create's taught
  where the town built it, not every elevator pulley.
- **Only processes**: news, states and story lines (a form gained, night falling, a law broken) stay Diary-only. The
  line follows "Plain words": what to do, in order, with which hand and key.
- **Recall with H**. With no card in view, look at a block and tap H. Its cards appear again for you and everyone
  nearby, as they did the first time (Ian, 2026-12-03: "we need some way to bring up tooltips of blocks we're
  looking at again"; `hints/HowTo`, `hints/client/HowToKey`). A block's cards are its `look` and `place` hints with a
  match; one not seen yet is seen then and goes into the Diary. Looking at no block, or at one with no card, H stands
  the last card you were shown again, before you, so an item's or a craft's card comes back too (Ian, 2026-12-04: "I
  don't know how to reopen them"). H was free in every situation and reads as "how to".

### The hint journal

Ian, 2026-12-16: "I'd also like a journal on the side of the screen that kinda helps surface those recent hints too." An
exception to "no words on the HUD" (§ Never). A slip of the Ledger's paper at the left edge holds the last four hints
you met (`hints/HintLog`, `hints/client/HintJournal`), process cards and plain Diary lines alike.

- **The newest is written out; the older ones are a headline each**, with the process's name and icon.
- **It opens** for a new hint, for as long as that takes to read (10 s at least), and while you look at a station one of the
  four tells of: that hint comes forward with the step you are on ("2/4"). Otherwise it folds to a tab with the newest
  one's name.
- **A process** shows what it is for and its first step until its block tells the next one; where no block can, every step.
- **Sneak and tap the How-to key (H)** to turn it: opens by itself, always open, hidden. Saved in
  `config/exile_core-hint_journal.toml` and in the Ledger's settings.
- **Clearing it** (Ian, 2026-12-17: "I also want to be able to clean up the journal"): sneak and hold H clears every hint;
  with the chat open, a click on the tab clears the one it names and brings up the next. Cleared hints stay cleared
  (`hints/HintClear`, saved with the hints seen) and stay in the Diary. A new hint opens the journal again.
- **Its place** is a third of the way down the left edge. The corner above is the look-at panel's and the room card's; when
  either reaches that far down, the journal steps below it (`ui/client/LookAtArea`). A headline wraps to two lines, and a
  plain line's headline is its first sentence.
- The server reads the list off the hints seen, once a second, so it survives a login and follows a change of character.

## Other homes for information

- **Progression is advancements** (`docs/progression/advancements.md`, since 2026-11-30 in place of the Leads): one tab
  per act and per trade, opened with L or the Ledger's Tree entry, and the pack's own parchment toast, never tracker
  text.
- **The Ledger** (J, or the book on the inventory; `ledger/client/LedgerBook`) is an open journal filling the screen, in eight chapters (Diary, Self,
  Home, Skills, World, Nature, Craft, Settings): a cloth tab each, the chapter's pages on slips along the top, and every
  page one click away by hovering a tab. A new page joins a chapter (`LedgerScreen.Spread`); it is not a ninth tab. Its
  art is `tools/gui/ledger_sprites.py`, and the Body page's plate, one per species and dressed from its look-kit form,
  `tools/gui/body_plates.py` (its `--check` fails on a stale plate). A page that keeps a record is written the way a
  journal keeps it, in the pen's kit (`LedgerInk`: `ruled` paper with a red margin, `dated` red headings, `glyph` pen
  marks, `outline` and `hatched` pen drawing), not as a list or a chart: the Diary by day, History as annals under red
  year headings with each event's sort in the margin and its timeline ruled in pen, Places as a sketch map (you a red
  cross, each kind its own mark, compass and scale) beside a gazetteer (`PlacesPage`). A place or a site is one click
  from a beam on it (`WorksBeam`).
- **Recipes are the Ledger's** (EMI is out, #1758): Catalogue, Recipes and Plan in the Craft chapter, drawn on its paper
  (`recipes/`, `ledger/client/{CataloguePage,RecipesPage,PlanPage}`). Over a thing on any screen R, U and A open what
  makes it, what it makes, and mark it; J opens the Catalogue and Escape goes back. A recipe is laid out, put on the Plan
  or chosen as the way to make a thing from the marks in its margin. Other mods' recipes are read through JEI, which
  shows nothing of its own.
- **First-steps hints** are written into the Ledger's **Diary** by the day they were met (`hints/ExileHints`, data in
  `exile/hints/*.json`), beside the places found that day.
  The HUD shows only a quill mark; a hint about a diegetic process also stands in the world once (above). Story lines (sealed doors, Recall learned, a form taken or lifted) are hint data too,
  and so is the *why* behind a refusal the player meets again and again: fire a hint trigger beside the `Cue.no`
  (a craft below its skill, a Trading Post outside a Market Hall) and the Diary says it once.
- **The HUD** (`ledger/client/LedgerClient`): skill ticker is icon plus bar; a red bookmark flutters when picks wait;
  sickness is coloured drops by the body figure; the full adrenaline bar glints.
- **Readable things are drawn on the block**: memorial and headstone text (`exile_legends/memorial/client/CarvedTextRenderer`).
- **Conditions and figures** go in tooltips (boss summon items have a lore line) or the Ledger (table effects on Meals).
