# Characters: sleepers and the creation sheet

Ian, 1 Dec 2026 (#1643): "I'd like players to have multiple character slots, please (we will also need a proper character
creation process: species / background / traits)."

An account keeps up to `exileSleepers` characters (default 3), the **sleepers**. One is awake and played; the others
lie asleep in their pods where they lay down. Each is made once, on the **creation sheet**: a name, a species, a
background, and traits bought with points (boons paid for with flaws).

Code: `mods/exile-core/src/main/java/com/cybersicilian/exile_core/character/` (server and wire),
`.../character/client/` (the two screens), and the pure rules in
`libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/character/` (tested by `CharacterRulesTest`).
Data: `mods/exile-core/src/main/resources/data/exile_core/exile/characters/`.

## What is per character, what is the account's

Ian, 1 Dec 2026: claims and standing are per character, like the body.

| Kept per character | Kept by the account (shared by every sleeper) |
|---|---|
| The look (own skin or a built look) and everything on the player entity: inventory, armour, ender chest, effects, health, food, XP, position, spawn point, recipe book | Statistics, and the account name in the tab list and server logs |
| Every attachment (Exile skills, background, feats, body ailments, the Ledger, Curios) | Attachments registered with `Characters.keepWithAccount` (today: `exile_core:hints_seen`) |
| Advancements (each sleeper's own file) | Scoreboard teams: a lock's team pass is the owner's account's team, but never for the account's other sleepers |
| Homes (the bed claim and its score), fitted locks, outpost deeds and their upkeep, hired hands' employer and the Ledger's notes | Command orders' commander (who gave an order on a unit) |
| Town standing: every townsperson's feelings, coin accounts at towns, service refusals, pickpocket grudges; Legends' kin and marriages, merchants' goodwill, caravan escorts, relief givers and callings | Chronicle entries' lists of who was there (history keeps the account) |
| Crime records (the law's perpetrator, victim and stolen-goods marks), Frontier's cryo pod and Iteration, the chronicle | |
| Skill credit for what a character built, set or took (#1676): machines' builds and first runs, CC programs' authors, Create trains' builders, cook's tables, rod holders, workshop batches, cooking vessels, fish trap nets, the overclocked machine, a store's first take. A sleeper earns nothing until it wakes | |

Every such key is `Characters.id(player)`, resolved back with `Characters.awake(server, id)`. The first character's id
is the account UUID, so everything keyed by UUID before characters existed stays with the first sleeper.

## The register (switching)

Sleepers hand over only at the Wake Hall's pods (Ian, 1 Dec 2026). Using a pod that isn't mid-wake opens the
register: a table of the account's sleepers (name, species, background, level, where they sleep by latitude, longitude
and altitude, last awake) with **Wake** and **Retire** on each row and **New sleeper** under it. Waking is one click;
retiring asks twice (the body and its advancements are deleted for good). The sleeper handing over lies down in the
pod; a kept sleeper steps out of its own pod as in a recall (no new Iteration), and a new one wakes in its pod with the
first wake's scene.

Hand-over is refused away from a pod (within 4.5 blocks of one), dead, asleep in a bed, in combat (hurt or hurting in
the last ten seconds) or falling; the Wake button says why. A world without the Wake Hall (no pods recorded, or no
Exile Frontier) lets sleepers hand over anywhere, from a **Sleepers** button on the pause menu.

How a swap works (`SleeperSwap`): the awake body is written to `<world>/exile_sleepers/<account>/<id>.dat` and its
advancements stashed beside it; then the body is emptied (inventory, effects, every attachment, attributes, tags,
recipes), filled from the target's file, and respawned the way the End's return respawns a player, so every mod
copies and resyncs its data through the clone and respawn events it already handles. The woken sleeper lands where it
lay down. Disk work comes first, so a failed write leaves the awake body untouched. `SleeperWokeEvent` fires after
every wake and every new character, for mods that keep per-character state.

## The creation sheet

Laid out as a party-RPG character creator (Ian, 1 Dec 2026: "more baldur's gate 3 esque", #1704). Page tabs across
the top, **Species, Background, Traits, Look**; the page's choices in a ruled list on the left; the sleeper itself in
the middle, standing on its pod's plinth in its look and at its species' height (drag to turn it; its head follows the
pointer), with the hovered choice written out under it; and its **character sheet** on the right, filling in as you
choose: the name with a **Roll** button (a name from the species' people, `docs/naming.md`; a slender body draws a
woman's name, a broad one a man's), the species' verb and price, the background's head start, trait and flaw, the
boons and flaws taken and the points left. Everything starts filled in (first species, first background, a rolled
look and name), so **Wake** works from any page; **Next** walks the pages in order, and **Roll all** draws a whole
sleeper at random (species, background, traits within the budget, look and name). A player's first character is made
in the pod on first login (no way back out of the sheet, unharmed while it is open); Exile Frontier's Wake Hall scene
plays once it is done. Players from before characters skip the sheet: their old self is their first sleeper, a Human
in their own skin.

Not taken from the party RPGs (README rules): no ability scores (rule 2, verbs not numbers), no class step
(backgrounds and skills are the class), no premade origin characters (lean; Roll all instead).

**Where races and backgrounds come from** (Ian, 1 Dec 2026): "DCSS is a major source of inspiration for races and
backgrounds". The screen follows BG3; the roster follows Dungeon Crawl Stone Soup: species with a few strong quirks
and a price, backgrounds as a starting kit and skills, translated into original names and the pack's levers. The
DCSS pass over species and backgrounds is #1707.

Code: `client/CreationScreen` (frame, tabs, columns), `Draft` (the choices so far), `Figure` (the sleeper on the
plinth), `SheetPanel` (the character sheet), `LookPage`, and `PaperList` (a ruled list).

### The Look page

Ian, 1 Dec 2026, by card: **a built look, own skin optional**. A sleeper wears either the account's own skin or a look
built here, and a built look replaces the account skin on that character for everyone who sees it (body, first-person
hand, wide or slim arms; the account's cape and elytra stay). The page starts on a rolled look in the species'
palette; **Your own** keeps the account skin.

A built look is a **body** (broad, or slender with the slim arms and a softer face), a **skin tone** and **eyes** from
the species' palette, a **hair** style (or none) and its **colour**, and **clothes** (the common folk's six). Colours
are swatches, styles step with arrows; every change shows on the figure at once. Changing species keeps the look and
moves only a tone (and eyes) the new species can't wear.

**Species palettes** (#1647, colour half): Humans and Smallfolk wear the six common tones with brown, blue or green
eyes. Every other species has a palette of its own, two or three tones and two eye colours: Mosskin moss, lichen and
fern; Wrought brass, copper and gunmetal with lamp or glass eyes; Tidekin tide, kelp and pearl; Starborn starlit,
moonpale and dawn; Duskfolk ash, dusk and umber with pale eyes; Cinderborn cinder, ember and slag with ember eyes;
Graven granite, sandstone and basalt; Shardborn quartz, amethyst and jade; Deep Ones abyss and brine; Kobolds rust and
ochre; Umvuthana clay and ebony; Piglins pink and bristle; Endlings void and warp with void eyes; Illagers pallid and
sallow. Features beyond colour (ears, gills, horns, snouts) are still #1647.

How it works: the look is `Appearance` (pure, `libs/exile-rules/.../character/`), kept in the character attachment
(saved, and synced to everyone who sees the player) and carried on the sheet. The kit it is built from is
`LookKit`, read from `assets/<ns>/exile_appearance/*.json` (tables merge); `python3 tools/skins/build.py` writes
Exile Core's (`sleepers.json`) and the species bodies (`textures/entity/sleeper/body/`), reusing the townsfolk's
bodies, hair and clothes from Exile Commons. A look becomes `Layers` (body, clothes, tinted hair) and is baked into one
texture by `look/client/LookBaker`, the same baker townsfolk use; `SleeperSkinMixin` hands it to
`AbstractClientPlayer#getSkin`. A look the kit can't draw (a resource pack without it) falls back to the own skin.

**Points.** A boon is any feat from the feats table and costs one point; each flaw gives one. Humans start with one
point. At most two boons and two flaws. A flaw must act in play (no text-only flaws), and a background's own flaw
can't be picked again. Boons are kept apart from feats bought with skill points, so they never use up the feat draft.

### Species

Each has one verb and one price (README rule 1: one job; rule 2: verbs, not numbers).

| Species | Verb | Price | People |
|---|---|---|---|
| Human | Many hands: one more trait point | none | settler |
| Smallfolk | Small: half height, upright through one-block gaps | Short reach (blocks −1, blows −0.5) | settler |
| Wrought | Riveted: never takes lung, pressure or wound sickness | Heavy in water (swim speed −60%) | artificer |
| Mosskin | Sun-fed: daylight under open sky slowly fills calories | Kindling: fire hurts ×1.5 | settler |
| Tidekin | Gills: breathe under water, swim +50% | Dries out: after ten minutes dry, slow and weak until wet | settler |
| Starborn | Light-bodied: falls slower, lands softer | The Star's pull: Resonance sickness ×2 | starwatch |
| Duskfolk | Darksight: sees in the dark with no sky overhead | Sun-sapped: weak in open daylight | settler |
| Cinderborn | Fireproof: flame, embers and magma never burn (lava does) | Doused: weak and slow while wet | settler |
| Graven | Stone-footed: no knockback, steps up a block without jumping | Earthbound: can hardly jump | artificer |
| Shardborn | Attuned: Resonance never sickens | Brittle: falls hurt ×2 | starwatch |

Duskfolk were called Delvers until 1 Dec 2026; "the delver" is the kobolds' envoy.

**The factions' races** (Ian, 1 Dec 2026: "each faction's races represented as options"). Each is kin to one Exile
Legends faction (`docs/mob-uses-and-factions.md`); its verb is that kinship (below, § Prejudice) plus one small
body trait, and its price is how townsfolk first take it.

| Species | Kin of | Verb: kinship and | Price: townsfolk start at |
|---|---|---|---|
| Deep One | Deep Ones (open) | digs under water as fast as on land | −20, uneasy |
| Kobold | Kobolds (open) | digs a third faster | −20, uneasy |
| Umvuthana | Umvuthana (open) | reaches a block further | −30, wary |
| Piglin | Cinder Host (locked) | blows knock back further | −50, wary |
| Endling | Gleaning (locked) | reaches blocks 1.5 further | −50, wary |
| Illager | Hollowed (locked) | sneaks twice as fast | −60, hostile |

The Hush and the Biters have no playable race: they are not peoples. Older species have small likings of their own:
Tidekin +10 with the Deep Ones' envoy, Mosskin +10 with the Umvuthana's, Duskfolk and Graven +10 with the kobolds'.

Each species has a palette of its own on the Look page (below); features beyond colour wait on #1647.

### Prejudice

A species' `regard` is how a people takes a stranger of that species before anything has happened between them
(`Relationship.firstImpression`, −100..100). Townsfolk judge by the `townsfolk` key; a faction's envoy judges by its
faction's id (`Relationship.people`, set by Exile Legends), and a species' kin faction is +25 (friendly) unless it
says otherwise. A feeling starts at the first impression, every deed moves it from there as before, and the daily
drift fades it back to the first impression instead of to neutral: a Piglin can win a town over, but strangers there
still start wary. An Illager starts below wary, so shops refuse them until a gift, courting, relief or an escort lifts
that person past −50 (Ian, 1 Dec 2026, by card: prejudice doubled from the first draft). A town's standing for a character (`Settlement.standing`) averages these feelings, so a town of
strangers starts where the species' prejudice puts it.

Kinship (`species.kin`, an Exile Legends faction id) does more than regard:

- **Left be.** Every member of the kin faction, locked factions too and raiders and invaders mid-raid, leaves the
  character be. A member the character strikes fights back, and for 30 seconds after striking any member of their own
  people the whole faction takes them for a foe (`FactionHooks.KIN_GRUDGE`).
- **Gifts count double.** A wanted gift handed to a member of an open kin faction steps the town's standing twice.

### Backgrounds, boons and flaws

Backgrounds are the existing table (`exile/backgrounds`, `docs/progression/skills-30.md`): a head start in skills, a trait and a
flaw. Boons are the feats table. Flaws are `exile/characters/flaws.json`: seven that act (burn-scarred, weak lungs,
thin-blooded, glass bones, thin-skinned, sickly, pressure-shy) and seven text-only ones that backgrounds name and that
can't be picked until they act (#1644).

## Levers (data format)

Species, flaws and feats carry the same `effects` object, combined per character (`Characters.effects`):

```json
{
  "attributes": [{"attribute": "minecraft:generic.scale", "amount": -0.5, "operation": "add_value"}],
  "sickness": {"lung_sickness": 0, "resonance_sickness": 2},
  "damage": {"#minecraft:is_fire": 1.5, "minecraft:cactus": 0},
  "verbs": ["sun_fed"],
  "trait_points": 1
}
```

- **attributes**: transient modifiers, id `exile_core:character/<n>`, reapplied when the set changes.
- **sickness**: a scale on exposure to an Exile Body sickness (`Sickness` ids); 0 means never.
- **damage**: a scale by damage type id or `#tag`; 0 cancels it.
- **verbs**: named behaviours with code of their own (`CharacterVerbs`: `sun_fed`, `dries_out`, `darksight`,
  `sun_blind`, `doused`).
- **trait_points**: extra points on the creation sheet.

A species also takes `kin` (an Exile Legends faction id) and `regard` (`{"townsfolk": -25, "<faction id>": 10}`),
both optional (§ Prejudice).

Feats with a lever-only verb get it from `exile/characters/feats.json` (`iron_stomach`, `thick_skin`); feats with code
of their own keep it.

## API for other mods

- `Characters.id(player)`: key anything kept per character by this, not `getUUID()`; `Characters.idOf(entity)` for
  an entity that may be a player.
- `Characters.awake(server, id)`: the online player playing that character, or null (asleep or offline).
- `Characters.is(player, id)`, `Characters.account(server, id)`: compare with a stored id; the account it belongs to.
- `Characters.keepWithAccount(attachmentId)`: an attachment that stays with the account across swaps.
- `SleeperWokeEvent`: after a wake or a new character (`fresh`).
- `Characters.sicknessScale(player, sickness)`, `Characters.effects(player)`: the character's levers.
- `Characters.species(player)`, `Characters.species(server, id)` (awake or asleep), `Characters.kin(player)`,
  `Characters.regard(server, id, people)`: the character's species, kin faction and first impression on a people.
- `Sleepers.awaitingCreation(player)`: the body waits for its first sheet; hold first-login scenes until it's done.
- `Characters.handOverAt(HandOverPlace)`: ties hand-over to a place (Exile Frontier registers the pods);
  `Characters.openRegister(player)` opens the register from it.

## Settings

- `/gamerule exileSleepers <n>`: sleepers per account (default 3). Lowering it never deletes a sleeper; it only stops
  new ones.

## Limits

- No boot or GameTest has run yet (#1645).
- Species differ by colour (their palettes) and Smallfolk by scale; ears, gills, horns and snouts are #1647.
- The register lists sleepers by name; it doesn't show their figures.
- Third-party mods that key data by account UUID share it across sleepers; ours key ownership, standing and skill
  credit by `Characters.id`.
