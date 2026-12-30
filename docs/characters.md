# Characters: sleepers and the creation sheet

Ian, 1 Dec 2026 (#1643): "I'd like players to have multiple character slots, please (we will also need a proper character
creation process: species / background / traits)."

An account keeps up to the server's character slots (default 3; see § Settings), the **sleepers**. One is awake and played; the others
lie asleep in their pods where they lay down. Each is made once, on the **creation sheet**: a name, a species, a
background, and traits bought with points (boons paid for with flaws).

Code: `mods/exile-core/src/main/java/com/cybersicilian/exile_core/character/` (server and wire),
`.../character/client/` (the two screens), and the pure rules in
`libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/character/` (tested by `CharacterRulesTest` and `CreationTraitsTest`).
Data: `mods/exile-core/src/main/resources/data/exile_core/exile/characters/`.

## What is per character, what is the account's

Ian, 1 Dec 2026: claims and standing are per character, like the body.

| Kept per character | Kept by the account (shared by every sleeper) |
|---|---|
| The look (own skin or a built look) and everything on the player entity: inventory, armour, ender chest, effects, health, food, XP, position, spawn point, recipe book | Statistics, and the account name in the tab list and server logs |
| Every attachment (Exile skills, background, feats, body ailments, the Ledger, Curios) | Attachments registered with `Characters.keepWithAccount` (today: `exile_core:hints_seen`) |
| Advancements (each sleeper's own file) | Scoreboard teams: a lock's team pass is the owner's account's team, but never for the account's other sleepers |
| Homes (the bed claim and its score), fitted locks, outpost deeds and their upkeep, hired hands' employer and the Ledger's notes | Command orders' commander (who gave an order on a unit) |
| Town standing: every townsperson's feelings, bead accounts at towns, service refusals, pickpocket grudges; Legends' kin and marriages, merchants' goodwill, caravan escorts, relief givers and callings | Chronicle entries' lists of who was there (history keeps the account) |
| Crime records (the law's perpetrator, victim and stolen-goods marks), Frontier's cryo pod and Iteration, the chronicle | |
| Skill credit for what a character built, set or took (#1676): machines' builds and first runs, CC programs' authors, Create trains' builders, cook's tables, rod holders, workshop batches, cooking vessels, fish trap nets, the overclocked machine, a store's first take. A sleeper earns nothing until it wakes | |

Every such key is `Characters.id(player)`, resolved back with `Characters.awake(server, id)`. The first character's id
is the account UUID, so everything keyed by UUID before characters existed stays with the first sleeper.

## The door (choosing at the world and server lists)

Ian, 2 Dec 2026 (#1844): "On each save or server, I should have 3 character slots - so instead of clicking on the world
or server, I click on a character (or create a new one!)".

The world list and the server list show, under each save's or server's own lines, the account's slots there: one card
per slot (the server's `slots`, default 3) with the character standing whole in the vanity clothes it wore last (the
register keeps each line's clothes as item and dyes, #1969; a cloak's design is left off, and a save from before shows
the bare look until that character has been awake once), its name (in up to two lines, cut short with … past that)
and its level, and an empty slot as **+ New**.
A click on a card joins as that character, so the save or server needs no click of its own. The one awake last has a
gold frame; the play arrow, a double click and the screen's join button still join as them. A card's tooltip names
the species and background and when it was last awake.

**Deleting** (Ian, 3 Dec 2026: "it should just be + New I think, with a delete button as well with confirmation"):
a hovered card shows a × in its corner. A click on it turns the card red, with the name and **Delete** and **Keep**;
any other click keeps the character too, and Delete's tooltip says what goes. A deleted character leaves the list at
once, and the save or server retires it at your next join from this computer: the door's answer (`Arrival`) carries
the deletions, kept until then in `<game dir>/exile_core/sleeper_retiring.dat` by account and place. A sleeper's
body and advancements go, as Retire does at the pods. A deleted awake character's body is dropped as an unfinished
one's is, and the one chosen arrives in its place: a plain join brings the sleeper awake most lately, or a new
character when none is left.

- A **save** is read from its own register file (`<save>/data/exile_core_sleepers.dat`), which keeps each line's look,
  its species' and background's names and the slot count for this. A save from before keeps no looks: its figures wear
  the own skin until each character has been awake once.
- A **server** can't be read before joining, so the roster it sends on login, character changes and about once a minute
  while playing (`CharacterNet.Slots`) is kept in `<game dir>/exile_core/sleeper_slots.dat` by exact server address and
  signed-in account. The launcher carries that file and pending deletions when player data is copied to an upgrade.
  Without a usable cached roster the row says **Join to load**; joining keeps the server's current character and the
  server supplies the roster. A first visit creates a character inside. A fresh update may take up to a minute to reach
  the list; no roster is requested by a server-list ping. Account skins use Minecraft's existing profile request and
  fall back to that account's default while it is unavailable.

At the door (`SleeperArrival`): while the client connects, a configuration task asks it who arrives
(`CharacterNet.Door`, answered by `Arrival`). When the player's file is read (`PlayerListArrivalMixin` on
`PlayerList#load`), the awake body is written to its sleeper file and the chosen sleeper's file is read in its place, so
the player arrives as that character where it lay down, before entering the world: no respawn. A new character arrives
in a newborn body and gets the creation sheet as a first login does, then wakes in its pod (Frontier). The account's game
mode and the attachments kept with the account carry over, as in a swap. A choice the register no longer allows (a full
roster, a sleeper retired since) joins as whoever was awake. A character whose sheet was never finished is dropped when
another is chosen.

Inside the world, sleepers still hand over only at the pods (below): the door is the choice of who comes in while no one
of the account is awake.

### When the Wake Hall is full

The eleven pods are shared. Each sleeper keeps a preferred pod and an independent Iteration count. If that
pod is cycling or someone is still inside, another free pod takes the wake. If all are occupied, the sleeper
wakes on clear floor inside the hall with the usual first scene, hints and credit. A returning player keeps
their saved position unless they left inside a pod that is now occupied. Recall follows the same placement
rules without advancing the Iteration. The server's concurrent player limit is separate.

## The register (switching)

Sleepers hand over only at the Wake Hall's pods (Ian, 1 Dec 2026). Using a pod that isn't mid-wake opens the
register: a table of the account's sleepers (name, species, background, level, where they sleep by latitude, longitude
and altitude, last awake) with **Wake** and **Retire** on each row and **New sleeper** under it. Waking is one click;
retiring asks twice (the body and its advancements are deleted for good). The sleeper handing over lies down in the
pod. A kept sleeper returns as in a recall (no new Iteration), and a new one gets the first wake scene.

Hand-over is refused away from a pod (within 4.5 blocks of one), dead, asleep in a bed, in combat (hurt or hurting in
the last ten seconds) or falling; the Wake button says why. A world without the Wake Hall (no pods recorded, or no
Exile Frontier) lets sleepers hand over anywhere, from a **Sleepers** button on the pause menu.

How a swap works (`SleeperSwap`): the awake body is written to `<world>/exile_sleepers/<account>/<id>.dat` and its
advancements stashed beside it; then the body is emptied (inventory, effects, every attachment, attributes, tags,
recipes), filled from the target's file, and respawned the way the End's return respawns a player, so every mod
copies and resyncs its data through the clone and respawn events it already handles. The woken sleeper lands where it
lay down. Disk work comes first, so a failed write leaves the awake body untouched. `SleeperWokeEvent` fires after
every wake and every new character, for mods that keep per-character state.

### One-pattern sleepers

A box on the creation sheet's bottom row, **One pattern**, off by default (Ian, 4 Dec 2026, by card: per character,
not a server mode; Terraria's hardcore characters; #2193). A one-pattern sleeper's first death is final: the grave
keeps what it carried as for anyone, and the Chronicle writes a major line (`pattern_lost`) in place of the usual
death. On the respawn the pods don't rebuild it (`OnePattern`, `Sleepers.patternLost`): it leaves the register, its
files are deleted, and the body is emptied to a newborn's (`SleeperSwap.newborn`: items, attachments, advancements and
recipes go; the account's own attachments stay) and waits in the pod for the creation sheet, as at a first login.
Deaths something takes back (a Grimalkin's life, a totem) don't count. The account's other sleepers and everyone else
on the server are untouched. The flag lives on `CharacterData` (`one_pattern`, and `pattern_lost` between the death
and the respawn, so a relog on the death screen still ends it); `Characters.onePattern(player)` reads it.

## The creation sheet

Laid out as a party-RPG character creator (Ian, 1 Dec 2026: "more baldur's gate 3 esque", #1704). Page tabs across
the top, **Species, Class, Background, Traits, Look, Clothes**; the page's choices on the left (a ruled list, or pictures); the sleeper itself in
the middle, standing on its pod's plinth in its look and clothes and at its species' height (drag to turn it; its head follows the
pointer), with the hovered choice written out under it; and its **character sheet** on the right, filling in as you
choose: the name with a **Roll** button (a name from the species' people, `docs/naming.md`; a slender body draws a
woman's name, a broad one a man's), the species' verb and price, the class's head start, kit, boon and flaw, the background's head start and keepsake, the
boons and flaws taken and the points left. Everything starts filled in (first species, first background, its clothes, a rolled
look and name), so **Wake** works from any page; **Next** walks the pages in order, and **Roll all** draws a whole
sleeper at random (species, class and its clothes, background, look and name, and as many boons as fit, taking only the flaws needed after the species' free points). A player's first character is made
in the pod on first login (no way back out of the sheet, unharmed while it is open); Exile Frontier's Wake Hall scene
plays once it is done. Players from before characters skip the sheet: their old self is their first sleeper, a Human
in their own skin.

**Class and background** (Ian, 4 Dec 2026: "a new variety of classes and species to accommodate the new skills, as well
as a background option", by card: a Baldur's Gate 3 background page). The **Class** page is what the data calls a
background (Crawl's: kit, head start, boon and flaw, § Backgrounds); the code and saves keep that name. The
**Background** page is who you were before the pod, as BG3's backgrounds are: two more skills at level 5, a keepsake
and its dialogue tags, and no boon or flaw (§ Backgrounds, The life before the pod).

Not taken from the party RPGs (README rules): no ability scores (rule 2, verbs not numbers), no premade origin
characters (lean; Roll all instead).

**Where races and backgrounds come from** (Ian, 1 Dec 2026): "DCSS is a major source of inspiration for races and
backgrounds". The screen follows BG3; the roster follows Dungeon Crawl Stone Soup: species with a few strong quirks
and a price, backgrounds as a starting kit and skills, translated into original names and the pack's levers. The
DCSS pass (#1707, all of it picked by Ian by card) made sixteen more species, reworked four, gave every background a
kit and twelve more of them, and marks the backgrounds that suit each species (§ Backgrounds). The **Background** page
lists them under their groups, with a ★ on the ones that suit the species chosen.

**Text** (Ian, 2 Dec 2026, "slop everywhere in character creation"): a line says what the choice does or what the
people are, with its number, in plain words. No jokes or aphorisms, and no design labels ("Verb:", "Price:"). The sheet on the right says what is
chosen; the text under the figure is for the choice under the pointer.

Code: `client/CreationScreen` (frame, tabs, columns), `Draft` (the choices so far), `Figure` (the sleeper on the
plinth, and the small ones in the Look page's cells), `SheetPanel` (the character sheet), `LookPage`, `ClothesPage`,
`ChoiceRows` (their words, swatches and pictures) and `PaperList` (a ruled list).

### The Look page

Ian, 1 Dec 2026, by card: **a built look, own skin optional**. A sleeper wears either the account's own skin or a look
built here, and a built look replaces the account skin on that character for everyone who sees it (body, first-person
hand, wide or slim arms; the account's cape and elytra stay). The page starts on a rolled look in the species'
palette; **Your own** keeps the account skin.

A built look is a **body** (broad, or slender with the slim arms and a softer face), a **skin tone** and **eyes**, and
one part in each of the kit's **slots** (Ian, 2 Dec 2026: "we need more character customization options"):

| Slot | Parts | Colours | Who |
|---|---|---|---|
| Hair | 54 and none | 27 | anyone |
| Beard | 14 and none | the hair's, or any of them | anyone |
| Ears, Horns, Tail, Back | 11, 12, 10, 11 and none | the skin's, or 14 inks | the species they suit |
| Face | 23 and none (muzzles, beaks, tusks, freckles, scales) | the skin's, or 14 inks | by part |
| Markings | 31 and none | the skin's, or 14 inks | by part |
| Scars, Tattoos, Make-up, Face paint | 13, 12, 8, 13 and none | inks (scars have none) | anyone |
| Odd eye | left or right | the eye colours | anyone |
| Outfit | 32 (Exile Legends adds 3) | its own | anyone |
| Physique | 10 and average | none | anyone |

**Physique** (Ian, 4 Dec 2026: "I want more hairstyles and body options"): slight, wiry, lanky, long-legged,
long-backed, athletic, stocky, burly, heavy and big-headed, or average. A physique is a build the species' own is
multiplied by (`LookKit.build`), so a stocky Kobold is still a Kobold. It trades length between body and legs, so the
height, the hitbox and the eyes stay the species' (`tools/skins/physiques.py` checks it). The own skin keeps the
species' build. Townsfolk roll a physique too (the kit slot's chance, an even pick) and are drawn in it
(`FolkRenderer` passes it to `SpeciesBody.drawing`); their hitbox doesn't change, and children don't have one (`GROWN`
in `tools/skins/folk.py`). The second twenty hairstyles are in `tools/skins/hair_more.py`.

A slot is a word at the top of the page; its parts are pictures of this sleeper wearing each, then their colours. Eyes
are 22: a tone's own, and the common ones any tone may have. Every change shows on the figure at once. Changing
species keeps the look and drops only what the new species can't wear.

**Species palettes** (#1647): Humans and Smallfolk wear the six common tones. Every other species has a palette of its
own, two or three tones and the eyes they are drawn with: Mosskin moss, lichen and
fern; Wrought brass, copper and gunmetal with lamp or glass eyes; Tidekin tide, kelp and pearl; Starborn starlit,
moonpale and dawn; Duskfolk ash, dusk and umber with pale eyes; Cinderborn cinder, ember and slag with ember eyes;
Graven granite, sandstone and basalt; Shardborn quartz, amethyst and jade; Deep Ones abyss and brine; Kobolds rust and
ochre; Umvuthana clay and ebony; Piglins pink and bristle; Endlings void and warp with void eyes; Illagers pallid and
sallow. The second sixteen: Grimalkins tabby, smoke and calico; Aerieborn plume, down and kestrel; Marshlings reed,
bogwater and treefrog; Aurochs roan, dun and pitch; Coilkin adder, coral and sand viper; Drakekin wyrm red, green and
white; Mantlefolk octopus, cuttle and ink; Myrmids carapace, chitin and honeypot; Barrowkin wrappings and bog tan;
Gravewoken wan and lividity; Smokeborn fog, char and blue smoke; Fellborn hellred, bruise and bile; Fenhulks fen and
peat; Torfolk tor, heather and red clay; Scentfolk jackal and brindle; Runehands anvil and ruddy. A
species' ears, horns, tails, fins, snouts and shells are parts only it (or the species like it) is offered.

How it works: the look is `Appearance` (pure, `libs/exile-rules/.../character/`: a body and a `Pick` per slot), kept in
the character attachment (saved, and synced to everyone who sees the player) and carried on the sheet. A look saved
before slots reads as `Appearance.beforeSlots`. The kit it is built from is `LookKit`, read from
`assets/<ns>/exile_appearance/*.json` (tables merge: a mod adds parts to a slot, or a slot):

- `tones`: `id, name, swatch, light` (its lightest shade), `species`, `eyes`, `body` (a texture with `{eyes}` and `{sex}` in it).
- `palettes`: name to `{id, name, colour, tint, common}`; `iris`: the texture a common eye colour is painted with.
- `slots`: `id, name, palette, follows` (a slot, or `tone`: whose colour a pick without one takes), `required`,
  `slender` and `broad` (how often a roll fills it), `z` (painting order), `view` (`head`, `body`, `back`: its pictures).
- `parts`: `id, name, slot, species` (none: any), `layers` (`texture`, `slim`, `tint`: `none`, `colour` or `tone`) and
  `shape` (`id`, `layers`): its boxes.

A look becomes `Layers` and is baked into one texture by `look/client/LookBaker`, the same baker townsfolk use;
`SleeperSkinMixin` hands it to `AbstractClientPlayer#getSkin`. A look the kit can't draw (a resource pack without it)
falls back to the own skin. `python3 tools/skins/build.py` draws all of it (`features.py`, `hair_art.py`,
`body_parts.py`; `--check` in CI) and writes `sleepers.json`.

### Species bodies

Ian, 2 Dec 2026: "player models should differ with species", and "not every species shares human proportions". A species
is told by its body, not only its colours:

- **Build**: how many times a human's the head, body, arms and legs are across, long and deep (`Build`, pure; every
  species but the Human has one). `SpeciesBody` scales and moves the posed player model's parts, in the world
  (`SpeciesBodyMixin`), in the hand (`SpeciesHandMixin`) and on the sheet's figure; armour, clothes, features and held
  things follow the parts. A held thing sits at the scaled hand but keeps its own size (`SpeciesHeldMixin`). Capes,
  cloaks and elytra hang from the build's neck and back, as wide as its chest and as long against what lies below the
  neck as a human's (`SpeciesBody.back`/`hang`: `CloakLayer`, `SpeciesBackMixin`, `SpeciesElytraMixin`). A build keeps about a human's height, so the hitbox and eyes fit; only `generic.scale`
  (Smallfolk, Torfolk) changes those. The own skin has the build too.
- **Features**: the parts it is born with (a Kobold's stubs, long muzzle, belly and tail). Picking the species puts them
  on and takes the last one's off (`LookKit.become`); a rolled look always has something of its own in those slots. Any of
  them can be changed or taken off on the Look page.
- **Tails for legs** (Ian, 4 Dec 2026: "Coilkin for example should have slitheries instead of feet, no?"): the Coilkin
  stands on a serpent's coil and the Mantlefolk on a skirt of arms, each a tail part drawn from the waist to the ground
  (`tail_coil`, `tail_mantle` in `tools/skins/body_parts.py`). A look wearing one draws no legs, and so nothing worn on
  them (`Legless`, in the world, on the sheet's figure and on townsfolk, whose renderer hands their look to
  `SpeciesBody.drawing`). Trousers and footwear are left off such a body altogether (Ian, 7 Dec 2026: vanity must not
  draw over the tentacles; `Legless.bare`), so nothing worn hangs among the arms. A worn shape's id carries its
  namespace (`exile_core:tail/mantle`): `Legless` matches the path. `forms.py` holds the rule both ways: a legless
  species has such a tail, and takes no leggings or boots.
- **The Mantlefolk slurp** (Ian, 7 Dec 2026: "give them a funny shlurping walking animation"): each arm of the skirt has
  a `stride`, a sixth of a step after the last round the skirt. Walking, an arm reaches fore and aft about its root, at
  full length while it is planted and pushing, bunched short and fat as it lifts and swings forward, so a ripple runs
  round the skirt (`WornMesh.stride`). Its curled tip turns with it.
- **Armour a body refuses** (`bare_head` to `bare_feet`, `BareBody`) shows where it matters: the species list carries
  the refused places in quarters after the verb and price, the sheet lists each ("No boots fit"), and both inventories
  block those armour slots and strike their outline in red, saying why on hover (`BodySlots.bare`, `BlockedSlot.strike`).
  The vanity place over a refused slot is barred too (Ian, 4 Dec 2026: "they shouldn't even have that vanity as an option
  or render"): its vanity and dye slots are not shown, it takes nothing and draws nothing (`Vanity.barred`), what was in it
  goes back in the pack (`Vanity.shed`, from BareBody's tick), and the Clothes page has no tab for it, rolls nothing
  there and draws nothing there on the figure (`Draft.barred`).
- **Bare slots**: scaled, shelled and stony folk have no hair or beard unless picked. What they took off comes back with
  the next species that has it.

The table is `tools/skins/forms.py`, written as `forms` in `sleepers.json`; it fails on a species without a form.
`python3 tools/skins/build.py --species out.png` draws every one, front and back.

### Icons on the sheet

Ian, 2 Dec 2026: "Species, backgrounds, traits good and bad, all need icons" (docs/feedback.md § Icons before words). Every
row of the lists has one, and so do the names on the sheet at the right. A species' is its own head, drawn live from
`LookKit.portrait` (`Figure.portrait`), so it can't differ from the body. Backgrounds (`background/<id>`), boons
(`perk/<id>`) and flaws (`flaw/<id>`) are sprites from `tools/skills/skill_icons.py`, whose `--check` fails on one without.
The Background page's origins (`origin/<id>`; Ian, 4 Dec 2026: "using chatgpt, backgrounds should have icons") are drawn
whole, one keepsake of that life each, from the ChatGPT sheet `tools/skills/icons/whole_drafts/origins_raw.png`.

Ian, 4 Dec 2026: "better facilitation of boons and flaws and organization, as well as icons (as well as racial
traits!)". So:

- **Racial traits are icons.** A species' verb and price (`species/<id>/verb`, `/price`) stand at the end of its row in
  the Species list and as icon rows under its name on the sheet; hovering one writes it out under the figure.
- **The Traits page is one table** (`client/TraitTable`): a row per trait group, its boons left of the rule and its
  flaws right of it, each as its icon; the name and what it does wait on hover. Above it the **trait points as gems**
  (filled when free, hollow when spent, crossed when over budget) and each column's slots taken (Boons 1/2). The class grants appear on the sheet. Optional choices fade when both slots are occupied.
- **The sheet's Traits block** shows the same gems, then every boon and flaw the sleeper will have: the background's
  (marked), those taken (click to drop), and a dotted slot for each still free (click to turn to the Traits page).

The groups are `exile/characters/trait_groups.json` (Body, Senses, Moving, Combat, Stealth, Beasts, Daily life), shared by
boons and flaws so each row sets a group's gains against its costs. Every active feat in `exile/feats/` except a knack
can be drawn as a creation boon, including entries in `written.json` without `deferred`. Each needs one group and its own
`perk/<id>` sprite. Run `python3 tools/skills/check_traits.py` and `python3 tools/skills/skill_icons.py --check`
to check group membership and the shipped art.

### Boxes

Ian, 2 Dec 2026: "better assets for this, and consider 3d layers". What stands clear of the body is boxes on the player
model's bones, with a texture of their own, in the part's colours:

- **A look's** (`character/client/FeatureLayer`): hair that hangs or stands, beards, ears, horns, muzzles, tails,
  fins. Long ones sway. A hat or helmet hides the hair over the crown; a cloak or elytra hides what is on the back.
  **What changes in play** (#1744) is in the species' form (`Form`; `glow`, `trail`, `grows` in `tools/skins/forms.py`):
  Starborn and Gravewoken glow faintly in the dark (the body and boxes drawn again, dim and at full light, over
  themselves, `RenderType.eyes`); Smokeborn give off wisps of smoke from the shoulders (`SpeciesTrails`, seen by
  everyone near); a Fellborn's horns grow a fifth again at each turning of its blood (`CharacterData.turnings`, synced;
  `WornMesh.draw` scales each box about where it meets its bone, so the horn stays rooted).
- **Clothes'** (`vanity/client/ClothesLayer`): a garment's texture is a shell on the body, its overlay a layer half a
  pixel thick with walls round every edge, and its boxes brims, collars, skirts, pouches.

`assets/<ns>/exile_shapes/*.json` holds them: `"<path>": {"wide": [{bone, at, size, uv, grow, pivot, turn, sway, stride}],
"slim": [...]}`, in the model's pixels. `look/client/Shapes` reads it, `look/client/WornMesh` builds one mesh per shape
and draws it in the wearer's pose. The skin's own overlays are thick in the world by 3D Skin Layers (in the pack) and
on the creation figure by `WornMesh.overlays`.
The client recycles texture names. When a name gets a new painted image, Skin Layers rebuilds the
wearer's mesh. To check it, switch between two same-width looks with different outer sleeves,
reload resources and inspect both wrists and the head on a second client. Repeat with account skin. `tools/skins/preview.py` draws the same mesh for review.

**Nothing passes through anything** (Ian, 4 Dec 2026: "work better so it doesn't clip through other parts"). Each
slot has a firmness (`firm` in the kit; `FIRM` in `tools/skins/sleepers.py`): hair 1, beard 2, worn clothes 3
(`LookKit.CLOTHES_FIRM`), tail 4, back 5, face 6, ears 7, horns 8. A firmer part is never buried in a softer one on the
same bone, or on the head and body, which share the neck as their pivot. The softer box is split round the firmer box's
bounds and on out to its own surface, away from the middle of its own bone, so an ear stands in a parting of the hair
or a hat's brim instead of vanishing into it, a horn rises out of a gap, a beard parts round a snout, and long hair
stops at a collar, ruff or hood. The pieces keep their texels, and the walls of the cut take those of the face looking
the same way. `LookKit.around` names the shapes a part is cut round, `Shapes.mesh(shape, slim, around)` and
`Shapes.garment(shape, fit, look, slim, around)` build and keep the meshes, and `WornMesh.cubes(cubes, around)` cuts
them. The player's `FeatureLayer` cuts the look round the clothes they show (`ClothesLayer.shapes`), `ClothesLayer`
cuts each garment round the look, and townsfolk do the same in `FolkLayer`. `tools/skins/carve.py` does the same for
the previews and sheets. Only a garment's boxes are cut, not its skin-tight shell. A part hidden by a cloak or helmet
cuts nothing.

### The Clothes page

Ian, 2 Dec 2026: "more cosmetic options please which the player starts with in their vanity slots". The page picks what
the sleeper wakes wearing in its vanity places (docs/dyes.md, `mods/exile-core/README.md` § Vanity): head (32), face
(15), neck (14), chest (31), hands (12), waist (13), legs (21), feet (19) and a cloak, 157 clothes in all, each in its
own colour or any of the 16 dyes, the cloak in any of its five cuts (cape, short, long, mantle, wide; shears recut it
in play, #2151) with any of the loom's designs that need no pattern item. Ian, 3 Dec 2026:
"comprehensive and extensive vanity options". Most backgrounds wake with an accessory of their trade too (the jeweller's
monocle and rings, the field engineer's goggles and tool belt). It starts on the background's clothes (`exile/characters/clothes.json`) and follows
the background until something is picked; **Roll clothes** draws some at random.

They are items in the vanity places, drawn over armour, and give only their resistances (docs/resistances.md). The sheet's are given once, into
empty places (`Wardrobe.dress`). A lost one is remade: a cap, a shirt, trousers or shoes on the stump, then any other
of its place at Chipped's workbench; a dye recolours it (`exile_core:dye_clothes`). Using one puts it on.

Some hats have a **second colour** (Ian, 4 Dec 2026: "hats like the wizard hats that have secondary colors should work
with secondary colors"): the pointed hat's stars, the hatbands of the bowler, top hat and wide brim, the straw hat's band
and the fez's tassel. They are drawn in a second grey material (`second`, `clothes.SECONDS` with each one's colour undyed)
that a second dye tints: the item's `exile_core:second_colour`, a third texture `<id>_second.png`, its icon's layer after the
cloth's. Two dyes with such a garment colour the cloth, then the second, in grid order; the Clothes page has a **Second
colour** row beside the colour.

Face pieces' straps (eyepatch, goggles, masks, veil, blindfold, spectacle arms) are thin boxes just over the skin
(`clothes_art.head_strap`), not a row of the face shell: the shell stands clear of a hat, so a strap painted on it floated
off a bald or narrow head.

`Garment` (pure) is an item, a colour, a design and a second colour per place on the `Sheet`. What may be picked is the item tags
`exile_core:starting_clothes/<place>` and the banner pattern tag `exile_core:starting_designs`: a pack adds to them.
The items are read from `exile_core/clothes.json` in the jar (`vanity/Clothes`), drawn and written by
`tools/skins/clothes.py`.

Their item icons (Ian, 2 Dec 2026: "we do need better vanity items here") are ChatGPT drafts fitted to 16 pixels:
`tools/skins/clothes_drafts/` holds the drafts and their prompts, `tools/skins/clothes_fit.py` fits them to `icons.png`
there (cloth exactly grey, so a dye tints it; trim in colour), and `clothes.py` reads that. A new garment needs a place
in a draft, then `clothes_fit.py`, then `build.py`.

**Points.** Boons cost one or two points and flaws give one or two. Humans start with one
point. At most two boons and two flaws. A flaw must act in play (no text-only flaws) and bite the species that takes it
(`spares`), and a background's own boon and flaw can't be picked again. Boons are kept apart from feats bought with skill points, so they never use up the feat draft.

### Species

Each has one verb and one price (README rule 1: one job; rule 2: verbs, not numbers), and verb less price is worth one
trait point, the Human's (§ Boons and flaws).

**Names read at a glance, like the Umvuthana** (Ian, 6 Dec 2026: "I want every race to have a name like the
Umvuthana", then, of coined words: "go ahead and use more stereotypical names"). A species' `name` in `species.json`
(and its dialogue tag) is one proper word that says what the people is through the stock root everyone knows: Latin or
Greek for the animal (Testudi, Caprini, Formici), the folklore figure (Merrow, Jotnar, Grendeli, Ifriti), or the
expected culture (Bastari, Ankhari, Medvedi). No names owned by other fiction (no Tabaxi, Skaven, Tiefling), and the
deep-hall smiths are never "dwarves". A kin race keeps its faction's name, as the Umvuthana do (Kobold, Piglin, Deep
One, Endling, Illager). Its `text` says plainly what it is. Ids never change, so saves, code and data keep the old
English ids (`smallfolk`, `tidekin`), and the code's comments still call species by them. The tables below give both.

| Species | Verb | Price | People |
|---|---|---|---|
| Adami (`human`) | Many hands: one more trait point | none | settler |
| Pipkin (`smallfolk`) | Small: half height, upright through one-block gaps, at a full-sized run | Grazer: even with Iron Stomach, meat and fish make them sick | settler |
| Automari (`wrought`) | Riveted: immune to lung, pressure and wound sickness. Crouch still on a powered block to recharge stamina | Heavy in water (swim speed −40%) | artificer |
| Sylvani (`mosskin`) | Sun-fed: daylight under open sky slowly fills calories | Kindling: once alight, burns until in water or crouched 2 seconds | settler |
| Merrow (`tidekin`) | Gills: breathe under water, swim +50% | Dries out: after twenty minutes dry, slow and weak until wet | settler |
| Astrali (`starborn`) | Light-bodied: fall slower, land softer and crouch in midair to trade a roll of stamina for two seconds of slow fall every 12 seconds | Tossed about: blows throw them twice as far | starwatch |
| Umbrani (`duskfolk`) | Darksight: sees in the dark with no sky overhead | Sun-sapped: weak in open daylight | settler |
| Ignari (`cinderborn`) | Fireproof: flame, embers and magma never burn (lava does) | Doused: weak and slow while wet | settler |
| Lithari (`graven`) | Stone-fleshed: no poison, wither, wound sickness or knockback | Earthbound: can hardly jump, steps up a block instead | artificer |
| Kristari (`shardborn`) | Drinks magic: half of what magic would do fills Resonance | Lit from within: above half Resonance they glow, and foes notice them from twice as far | starwatch |

Duskfolk were called Delvers until 1 Dec 2026; "the delver" is the kobolds' envoy.

**The second sixteen** (Ian, 1 Dec 2026, by card: all sixteen), from Crawl's roster under names and text of our own:

| Species | Verb | Price | People |
|---|---|---|---|
| Bastari (`grimalkin`) | Nine lives: the first nine blows that would kill you leave you at one heart instead | Cat-boned: no chest or leg armour fits you | settler |
| Aviari (`aerieborn`) | Wings: you glide as on an elytra, with none worn | Hollow-boned: no chest armour fits over wings | starwatch |
| Ranari (`marshling`) | Leap: you jump two blocks high and a long way, and land soft | Ungainly: you walk 10% slower | settler |
| Taurani (`aurochs`) | Horns: whoever strikes you up close is butted back and hurt | Crowned: no helm fits over horns | settler |
| Ssarith (`coilkin`) | Coils: a foe you strike up close is held fast for a moment | Legless: no leggings or boots fit you | starwatch |
| Draconi (`drakekin`) | Breath: sneak and use an empty hand to breathe a cone of flame, once in thirty seconds | Cold-blooded: under open sky where snow falls you are slow and weak | hollowed |
| Krakeni (`mantlefolk`) | Eight arms: all six accessory slots are open to you from the start | Soft-bodied: no armour but a helm fits you | settler |
| Carcini (`crustfolk`) | Armoured shell: 3 armour and underwater breathing. A bare punch in water slows and weakens a submerged non-boss monster for 3 seconds every 5 seconds | Heavy: a larger body and 20% slower movement | holdfolk |
| Formici (`myrmid`) | Mandibles: bare hands dig as a stone pick and shovel do, as iron from level 15 and diamond from 35 | Set pace: nothing hastens you, slows you or moves you from place to place by magic | artificer |
| Ankhari (`barrowkin`) | Unfed: you never hunger or starve | Dry: no brew can be drunk, and no meal gives you hearts or experience | starwatch |
| Revenari (`gravewoken`) | Fed by death: each kill mends your wounds. Idle Mending saves half as much again, up to 1½ hearts | Unmendable: no medicine, brew or spell heals you | hollowed |
| Ifriti (`smokeborn`) | Blood-fire: below a quarter Resonance, spend a heart to refill it, down to half health. Ward of Faith cannot reduce the cost | Guttering: your Resonance never refills by itself | starwatch |
| Infernari (`fellborn`) | Turning blood: pass your fire to a monster in melee every 15 seconds. A boon wakes at levels 10, 25 and 45 | Tainted: a flaw wakes in you at levels 10 and 45 | hollowed |
| Grendeli (`fenhulk`) | Knitting flesh: your wounds close by themselves, slowly, while you are fed | Bottomless: calories burn twice as fast | settler |
| Jotnar (`torfolk`) | Towering: a quarter taller than a settler, you reach a block further with tools and blows | Too big: no animal can carry you, and you go through a two-block doorway only crouching | hollowed |
| Canidi (`scentfolk`) | Keen nose: crouch still a moment, and living things within sixteen blocks show through walls | Thunder-shy: thunder overhead leaves you slow and weak unless you have a roof over you | settler |
| Brokkar (`runehand`) | Rune-hand: the enchanting table, the anvil, and reforging and augmenting cost you no Resonance | Tomeless: you can cast no spell from a tome | artificer |

How some of them work: the nine lives are counted on the character and never come back; breath is a six-block cone (30 s);
coils hold for two seconds and never hold a boss; horns rest three seconds between hits; the smoke's hearts burn down to half and no further; the set pace
refuses speed, slowness, haste and fatigue effects and every teleport but a command's; a Fellborn's woken boons are
feats and its woken flaws show on the Ledger's Self page; the scent shows creatures to that player alone; the Runehand's
verb lends from the pool's capacity on the screens that charge Resonance (enchanting table, anvil, Apothic's tables,
reforging, augmenting) and pays nothing, and its price stops a spellbook's casts, not scrolls, cards or imbued gear.

**The third eight** (Ian, 4 Dec 2026, by card: about eight, "to accommodate the new skills"): beastfolk whose verbs lean
on the odd skills (Napping, Rummaging, Pest control, Jumping, Skating, Standing still), each suiting the new classes.
Their verbs are new; their prices reuse levers other species and flaws already have (`OddVerbs`).

| Species | Verb | Price | People |
|---|---|---|---|
| Testudi (`shellback`) | Shell: half projectile damage. Crouch within half a second before impact to block one shot every 6 seconds | Plodding: you walk 10% slower | settler |
| Myconi (`sporeling`) | Spore puff: foes that strike you up close are blinded and slowed for 2 seconds | Dries out: twenty minutes without water or rain leave you slow and weak until you are wet | settler |
| Pingari (`floekin`) | Frost-fat: frost and powder snow never hurt you, swim 25% faster | Overheats: in hot lands under open sky by day, you are slow and weak | settler |
| Caprini (`capran`) | Sure-hoofed: you walk straight up one-block steps and land safely from 6 blocks | Bleater: foes notice you from half again as far. Stock Still only halves their range | settler |
| Medvedi (`ursan`) | Hibernate: a night's sleep mends all your wounds | Bottomless: calories burn twice as fast | settler |
| Skritchi (`gnawling`) | Vermin-kin: vermin ignore you unless struck. Crouch and hit a common monster to call up to three idle vermin within 12 blocks every 15 seconds | Plague-bitten: wounds get infected twice as fast | settler |
| Opossari (`possumkin`) | Play dead: crouch still at half health or less to lose non-boss foes. Dealing damage reveals you for 6 seconds | Skittish: heavy hits knock your item loose or cost a roll of stamina empty-handed, at most once every 10 seconds | settler |
| Bandari (`ringtail`) | Light paws: you move at a crouch as fast as you walk | Night creature: open daylight weakens you | settler |

How they work: the shell halves anything in `#minecraft:is_projectile`; a spore puff blinds and slows the striker for
2 seconds (every 8 s), and a mob loses its target; overheating is a biome hotter than 1.0 (deserts, savannas,
badlands) under open sky by day; hibernating mends every wound when a night is slept through, not when a bed is left;
vermin are the `exile_core:vermin` tag; playing dead drops every non-boss foe's aim within 24 blocks while crouched
still at half health or less.

**The factions' races** (Ian, 1 Dec 2026: "each faction's races represented as options"). Each is kin to one Exile
Legends faction (`docs/mob-uses-and-factions.md`); its verb is that kinship (below, § Prejudice) plus one small
body trait, and its price is how townsfolk first take it.

| Species | Kin of | Verb: kinship and | Price: townsfolk start at |
|---|---|---|---|
| Deep One (`deep_one`) | Deep Ones (open) | digs under water as fast as on land | −20, uneasy |
| Kobold (`kobold`) | Kobolds (open) | foes notice you from 30% closer | −20, uneasy |
| Umvuthana | Umvuthana (open) | crouching still in open daylight heals players within 6 blocks after 5 seconds unhurt, once per recipient per 6 seconds | −30, wary |
| Piglin (`piglin`) | Cinder Host (locked) | sprinting into a foe gores and throws it, every 8 s | −50, wary |
| Endling (`endling`) | Gleaning (locked) | sneak and use an empty hand: blinks up to 10 blocks, every 30 s | −50, wary |
| Illager (`illager`) | Hollowed (locked) | its blows finish any common foe left at 15% health or less | −60, hostile |

The Hush and the Biters have no playable race: they are not peoples. Older species have small likings of their own:
Merrow (`tidekin`) +10 with the Deep Ones' envoy, Sylvani (`mosskin`) +10 with the Umvuthana's, Umbrani (`duskfolk`) and Lithari (`graven`) +10 with the kobolds'.

Each species has a palette of its own on the Look page (below); and the parts it alone can wear.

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

### Home settlements

Ian, 3 Dec 2026: "When you choose a race, it should also give you the option of 'home settlements' - 3 random ones in
the world that have a decent population of your species at random". By his card, every character still wakes at the
Wake Hall: the home is where it is from, not where it starts.

- **Towns have folk of many species.** Every town keeps a mix (`Settlement.folk`): one species of its builders' people
  leads it with 50 to 70 percent, and one to three others of any species share the rest. A faction's race never leads
  a town. Commons' towns are Settler-built; a settlement of the history is led by the people who built it. Each
  townsperson takes the kind their town is furthest short of (`Folk.next`), kept on the ledger (`Townsperson.species`)
  and drawn in that species' tones, ears, horns and tails (`TownspersonEntity` syncs it to `FolkRenderer`).
  Specialists keep their own looks. Townsfolk from before get theirs at the next dawn.
- **The offer.** Under the species list, the Species page lists three homes for the species picked: places where it
  is at least a fifth of the folk (`Folk.DECENT`), drawn at random, the same three each time the sheet opens for that
  character. Each row shows the head of the species most of its folk are, its name and your species' share; hovering
  shows how far and which way it lies from the Wake Hall and who lives there. The first is picked to start with, a new
  species re-picks, and **Roll all** draws one. A world with too few decent places tops up with the ones where most of
  that species live, then with the places nearest the hall, where the character would be a stranger (0%); only a
  world with no village near the hall, no towns and no history offers none ("No town known yet").
- **Where the places come from** (`Homes.Source`): Exile Commons' towns with people in them; the villages and faction
  capitals within about 2,000 blocks of the hall that no town stands on yet (`VillageHomes`, Ian's playtest of
  11 Dec 2026: a new world offered nothing, since a town is only founded once its villagers load), charted from the
  structure placement before the spawn is prepared, once per world, each with the name its place gives and a
  Settler-led mix, which the town founded there later adopts; and Exile Legends'
  seats and hamlets of the history still standing when the world was made, by the name their people gave them
  (`RealmHomes`). A history settlement taken as a home is planned to be raised when its ground loads (the world turn's
  hamlets, `RealmHamlets`), under that name and with that mix, so it is a real town when the character gets there.
- **What a home does.** Its folk start friendly to the character (+25, as a kin faction's envoys do, unless their
  first impression is warmer), and the home is written into the character's record of places (key
  `exile_core:home`, a village), so the atlas, the compass bar (within 1,024 blocks) and the Ledger show it from the
  first day. Kept per character in `<world>/data/exile_core_homes.dat`; characters from before have none.
- **Own kind.** A townsperson of the character's own species starts friendly to it too (+25), whatever the
  townsfolk's prejudice: a town's Kobolds are not uneasy about a Kobold.

### Backgrounds

A background is Crawl's: **a starting kit plus a skill head start**, and one boon and one flaw (#1707; Ian, 1 Dec 2026, by
card: all twelve of the first new ones; 2 Dec: "more unique and interesting boons and penalties … same with races and
classes"; 4 Dec: twelve more, in two new groups, for the odd skills). Forty-three, in eight groups, kept by hand in `exile/backgrounds/landfall.json`. The kit is handed over when the sheet
is signed, and the boon with it (`BackgroundPick`; characters made before backgrounds had boons get theirs at login). The
Unremembered draws its two skills and two one-point boons at random and is handed another background's kit. Each of the 42 class boons in `feats.json`
belongs to one background. The sheet calls these **classes** (above).

| Group | Background | Head start | Kit | Boon | Flaw |
|---|---|---|---|---|---|
| Warriors | Sellsword | Warrior and sentinel | a flint sword and two bandages | Last Stand | Butterfingers |
| Warriors | Woodsman | Logging and archery | a flint hand axe and cordage | Stock Still | Claustrophobic |
| Warriors | Gunhand | Gunnery and gunsmithing | a gun lock, gunpowder and a flint throwing knife | Unshaken | Powder-deaf |
| Warriors | Pit fighter | Warrior and throwing | two throwing knives and a traveller's helmet | Barehanded | Old wound |
| Warriors | Footpad | Lockpicking and throwing | four lockpicks and a throwing knife | Light Step | Jumpy |
| Warriors | Cloistered | Agility and dodging | bandages and herb tea | Arrow Catcher | Squeamish |
| Warriors | Bounty hunter | Bounty hunting and looting | a flint sword, a throwing knife and cordage | Marked | Old wound |
| Zealots | Chorister | Performance and warding | a flute and two bandages | Rally | Soft hands |
| Zealots | Ember acolyte | Warrior and firemaking | a bow drill, torches and charcoal | Fire-Blooded | Burn-scarred |
| Zealots | Blood-oathed | Warrior and last legs | a pair of flint daggers and raw beef | Overreach | Heavy-footed |
| Zealots | Vigilkeeper | Watchkeeping and warding | torches, a bandage and herb tea | Light Sleeper | Afraid of the dark |
| Zealots | Penitent | Fasting and bravery | candles, a bow drill and herb tea | Ward of Faith | Afraid of the dark |
| Spellblades | Garrison artificer | Summoning and siegecraft | four clay soldiers and gunpowder | Sapper | Powder-deaf |
| Spellblades | Spellsword | Warrior and channeling | a flint sword and two Magic Missile scrolls | Grudge | Thin-blooded |
| Spellblades | Hexshot | Archery and arcana | a sling and two Firebolt scrolls | Night Eyes | Glass bones |
| Spellblades | Threadwalker | Channeling and dodging | a flint dagger and two Teleport scrolls | Hard Landing | Queasy |
| Mages | Hedge mage | Channeling and arcana | three Lightning Bolt scrolls | Polyglot | Thin-blooded |
| Mages | Hedge chemist | Alchemy and foraging | a mortar and pestle, and dried herbs | Iron Stomach | Weak lungs |
| Mages | Sexton | Grave robbing and summoning | a flint mattock, bones and a Raise Dead scroll | Death Grip | Sickly |
| Mages | Stormcaller | Storm chasing and channeling | two Electrocute scrolls and a lightning rod | Resonant Body | Jumpy |
| Adventurers | Cartographer | Exploration and agility | a sketching kit, a compass and eight torches | Wayfinder | Vertigo |
| Adventurers | Drifter | Tailoring and trade | a sleeping bag and a cloak | Hardy Traveller | Rootless |
| Adventurers | Fisher | Fishing and throwing | a fishing rod and cordage | Weatherwise | Claustrophobic |
| Adventurers | Stockman | Husbandry and hunting | two leads, wheat, alfalfa and bones | Loyal Beasts | Heavy-footed |
| Adventurers | Potholer | Spelunking and mining | a flint pick, torches and cordage | Sure-Footed | Weak lungs |
| Adventurers | Relic hunter | Salvage and exploration | a brush and a spyglass | Diver | Notorious |
| Adventurers | Skin-changer | Disguise and hunting | a husk's head and raw hides | Beast Friend | Notorious |
| Adventurers | Unremembered | drawn: two at random | another background's, at random | two random one-point boons | Butterfingers |
| Adventurers | Caravan guard | Caravaneering and navigation | a compass, a lead and four ash flatbreads | Road-hardened | Rootless |
| Tradesfolk | Smith's apprentice | Smithing and mining | raw copper, charcoal and a pick-head mould | Flint Fingers | Burn-scarred |
| Tradesfolk | Field engineer | Engineering and construction | a wrench, two cogwheels and andesite alloy | Packrat | Nearsighted |
| Tradesfolk | Homesteader | Farming and cooking | a flint kama, wheat and cabbage seeds, and bone meal | Thick Skin | Picky eater |
| Tradesfolk | Jeweller | Gemcutting and enchanting | a carving chisel and three amethysts | Magpie | Glass bones |
| Tradesfolk | Beekeeper | Gardening and allergies | four glass bottles and a campfire | Stingproof | Jumpy |
| Rogues | Burglar | Burglary and sneaking | three lockpicks and a flint dagger | Cat's Feet | Notorious |
| Rogues | Smuggler | Smuggling and helm | a boat and cordage | Wader | Claustrophobic |
| Rogues | Con artist | Lying and forgery | a book and quill and eight sheets of parchment | Silver Tongue | Squeamish |
| Rogues | Highwayman | Highway robbery and riding | a flint sword and a lead | Quick Draw | Heavy-footed |
| Oddballs | Stuntman | Falling and jumping | a water bucket and two hay bales | Hard-headed | Glass bones |
| Oddballs | Gourmand | Eating and licking | a cake, three ash flatbreads and two apples | Always Room | Picky eater |
| Oddballs | Layabout | Napping and standing still | a sleeping bag and herb tea | Idle Mending | Nearsighted |
| Oddballs | Ratcatcher | Pest control and trapfinding | a flint dagger and torches | Terrier | Sickly |
| Oddballs | Gravecheat | Recovery and resilience | bandages and candles | Shallow Grave | Thin-blooded |

### The life before the pod (the Background page)

Ian, 4 Dec 2026, by card: "New BG3-style page". Who the character was before it slept, picked apart from its class:
**two more skills at level 5 and a keepsake**, and its dialogue tags (below). No boon and no flaw, so trait points stay
the species' and the flaws'. Fifteen, kept by hand in `exile/characters/origins.json` (code: `Origin`, an *origin*, so
the class keeps the data's old name). Their skills are odd skills no class starts, so the two pages never overlap. The
keepsake is handed over with the class's kit (`Sleepers.fill`); the pick is kept on the character (`CharacterData.origin`).
Characters made before the page have none.

| Background | Who you were | Head start | Keepsake |
|---|---|---|---|
| Urchin | You grew up on the streets. | Pickpocketing and rummaging | three ash flatbreads |
| Convict | You served time, and broke out of some of it. | Doing time and intimidation | a prison bowl |
| Gentry | You were born to land and a title. | Hosting and tax evasion | four garnet beads |
| Busker | You played for garnet beads in squares and taverns. | Musicianship and carousing | a flute |
| Temple novice | You kept a temple's books and buried its dead. | Reading and undertaking | two candles |
| Archivist | You kept a library's records. | History and linguistics | a book |
| Veteran | You fought a long campaign and led others in it. | Commanding and coaching | two bandages |
| Deserter | You ran from a war and have been lost since. | Running away and getting lost | a cloak |
| Hill-born | You grew up in the high country, where winters are long. | Bushcraft and shivering | two raw hides |
| Guild clerk | You kept a guild's books, hands and stores in order. | Middle management and tidying | eight sheets of parchment |
| Haunted | Something followed you out of the dark once. | Insomnia and getting ambushed | four torches |
| Local hero | You saved your village once, and it still talks about it. | Gossip and gift giving | a mystical red flower from home |
| Courier | You carried letters between towns, on foot or on any cart going your way. | Sprinting and hitchhiking | three sheets of parchment and a length of cordage |
| Deckhand | You worked the decks of river barges. | Swimming and deep breaths | cordage |
| Stablehand | You looked after other people's horses. | Petting and rustling | three portions of horse fodder |

Kit items are `{id, count, materials?, components?}`: `materials` names the Tinkers materials a tool is made of
(prefabs of flint, Act 0), `components` is any data component, as a scroll's spell. An item whose mod is missing is
left out.

**Backgrounds that suit a species** (`recommended` in `species.json`) get a ★ on the Background page and "suits" in the
text under the figure. Any species may still take any background.

| Background | Suits |
|---|---|
| Sellsword | Human, Graven, Kobold, Piglin, Illager, Marshling, Aurochs, Coilkin, Myrmid, Fellborn, Fenhulk, Torfolk, Runehand |
| Woodsman | Smallfolk, Mosskin, Umvuthana, Aurochs, Myrmid, Capran, Ursan |
| Gunhand | Wrought, Piglin |
| Pit fighter | Tidekin, Graven, Umvuthana, Piglin, Aurochs, Barrowkin, Gravewoken, Fellborn, Fenhulk, Torfolk, Ursan |
| Footpad | Smallfolk, Duskfolk, Kobold, Endling, Illager, Grimalkin, Mantlefolk, Possumkin, Ringtail |
| Cloistered | Graven, Aurochs, Gravewoken, Runehand, Shellback |
| Bounty hunter | Torfolk, Scentfolk |
| Chorister | Umvuthana |
| Ember acolyte | Cinderborn, Umvuthana, Piglin, Aerieborn, Coilkin, Drakekin, Smokeborn, Fellborn, Torfolk, Scentfolk, Runehand |
| Blood-oathed | Piglin, Aurochs, Gravewoken, Fellborn, Fenhulk |
| Vigilkeeper | Starborn, Duskfolk, Graven, Scentfolk |
| Penitent | Barrowkin, Gravewoken, Shellback |
| Garrison artificer | Wrought, Tidekin, Marshling |
| Spellsword | Cinderborn, Shardborn, Endling, Aerieborn, Marshling, Scentfolk, Runehand |
| Hexshot | Starborn, Kobold, Illager, Marshling, Myrmid, Scentfolk |
| Threadwalker | Shardborn, Endling, Grimalkin, Aerieborn, Smokeborn |
| Hedge mage | Human, Starborn, Shardborn, Deep One, Grimalkin, Aerieborn, Coilkin, Drakekin, Mantlefolk, Barrowkin, Smokeborn, Fellborn, Torfolk |
| Hedge chemist | Mosskin, Coilkin, Drakekin, Mantlefolk, Myrmid, Sporeling |
| Sexton | Duskfolk, Shardborn, Deep One, Illager, Barrowkin, Gravewoken, Fellborn, Sporeling, Gnawling |
| Stormcaller | Starborn, Endling, Grimalkin, Aerieborn, Drakekin, Smokeborn, Torfolk |
| Cartographer | Smallfolk, Starborn, Capran |
| Drifter | Human, Smallfolk |
| Fisher | Tidekin, Deep One, Marshling, Floekin |
| Stockman | Mosskin |
| Potholer | Duskfolk, Kobold, Mantlefolk, Myrmid, Gravewoken, Fenhulk, Capran, Gnawling |
| Relic hunter | Endling, Barrowkin |
| Skin-changer | Tidekin, Grimalkin, Coilkin, Drakekin, Mantlefolk, Fenhulk, Scentfolk |
| Unremembered | Human, Scentfolk |
| Caravan guard | Shellback, Floekin, Capran |
| Smith's apprentice | Wrought, Cinderborn, Graven, Runehand |
| Field engineer | Wrought |
| Homesteader | Mosskin, Shellback, Sporeling |
| Jeweller | Shardborn, Kobold, Grimalkin |
| Beekeeper | Mosskin, Sporeling, Ursan |
| Burglar | Smallfolk, Kobold, Grimalkin, Gnawling, Possumkin, Ringtail |
| Smuggler | Tidekin, Deep One, Floekin, Gnawling |
| Con artist | Human, Illager, Possumkin, Ringtail |
| Highwayman | Piglin, Illager, Ringtail |
| Stuntman | Aerieborn, Marshling, Floekin, Capran |
| Gourmand | Smallfolk, Fenhulk, Ursan, Ringtail |
| Layabout | Shellback, Sporeling, Ursan, Possumkin |
| Ratcatcher | Kobold, Gnawling |

### Boons and flaws

Ian, 2 Dec 2026: "more unique and interesting boons and penalties … that are more balanced. Same with races and classes."

[Playtest each creation choice](creation-playtests.md) with a matched character on the same route.

**The draw.** Each new sleeper gets ten boons and ten flaws to choose from. Take up to two of each.
The class already supplies its own traits. Changing class or species replaces ineligible options from the
same shuffled order, dropping a pick if it leaves the offer. Roll All picks from the current combination’s draw.
Reopening, reconnecting and reloading the same data preserve the draw. Completing the sleeper consumes it.
Custom packs with fewer eligible entries show all they have. Level-up drafts exclude traits incompatible with your current picks. A bought-off class flaw no
longer restricts those drafts. Each roster has 356 entries.

**Incompatible Traits.** Class grants and their substitutes remove conflicting choices before the ten
are counted. Optional conflicts stay visible. A cross marks a conflict and the tooltip names the pick to drop. Roll All,
Unremembered and turnings also respect these pairs. Characters already holding a pair keep both.
Silver Tongue and Notorious still cancel.

**Studying a Passage.** One study trait at most appears in a draw. Each describes what helps this
character. For example, with Dyslexia, carry a plain book as a reference or reopen the same passage.
An unsupported attempt retains known words, phrasebooks and interpreters. Guesses, reading bonuses
and first-study credit wait until you have that support. Already studied passages, mastered tongues,
plain directions, speech, signs and menus are unaffected. The reminder names the support.

**Situational Flaws.** Each active condition has its own eight-second recovery, except study.
Travel checks movement once per second. Nearby blocks are within two blocks horizontally and from one
below to two above. Nearby creatures are within six blocks. Dim means light 6 or less and bright means
12 or more. Dawn starts the day and lasts 2,000 ticks. Noon and midnight extend 1,500 ticks to either
side and dusk extends 1,200. Use the sun over the player for all four windows. A mark reveals you
and doubles detection range. An alarm costs one dodge roll of stamina even on an empty road.
It draws idle monsters with a clear view within 16 blocks. The action bar names the flaw.

Block reach and attack speed penalties cut the affected attribute by one third. A misstep reduces
jump strength by 20%. These effects last six seconds. Repeating one refreshes its timer at the same
strength. Slow Reload puts the fired bow or crossbow type on cooldown for three seconds, even on a miss.

Strain costs a roll and halves stamina recovery for six seconds, 30 seconds after food or drink,
or a minute after sleep. It shares the half-speed floor with Thin-blooded. The longest remaining
timer wins. Extra food costs use the body's calorie burn rate. A character without bodily needs
takes strain instead. Formici cannot draw flaws that impose Slowness or Mining Fatigue.
Earlier grants of those effects cost strain. Ankhari skip meal and drink flaws. A completed
night away from a bed still counts as sleep. A permission check
on a crop does not count as a harvest or placement.

Add a situational flaw with its ID as its only verb and a `trigger` in `characters/flaws.json`.
`on` selects the server action, `when` uses dialogue gate syntax (space for AND, | for OR,
! for absence), and `cost` selects a consequence. Add any immune species under `spares`.
Enter each incompatible pair once in `trait_groups.json`. The server mirrors it for both directions.

The server saves a pending seed per account in the world register. TraitDraw reconstructs the same order
to check submitted sheets. A flaw family supplies at most one variant. The three color vision variants
use an approximate world filter before the HUD. Menus and item icons keep their usual colors.
See [the individual trials](creation-playtests.md#flaws) for the full list.

**One slot per choice.** Two dots mark a two-point trait. **Packrat**, **Last Stand** and **Idle Mending**
cost two points each. **Nearsighted** and **Butterfingers** give two each. Everything else costs or gives one.
Packrat buys a whole row for the entire campaign, Last Stand can reverse a death each day, and Idle Mending
offers repeatable healing without supplies. The larger risks restrict sight or put the held item on the ground.

A character with no free point can take Packrat for two ordinary flaws or for Nearsighted alone. An Adami
can take it for one ordinary flaw. A second boon still fits if the points cover it. Class traits balance
separately and never spend or grant optional points. The player can still choose extra flaws deliberately.

**When effects meet.** A perk can soften a price. A player who takes both still needs to
choose a route, ration, weapon or moment to rest.

- Start with the species' standing. Silver Tongue grants up to 20, capped at half of any kin penalty.
  Silver Tongue and Notorious cancel each other before the kin cap applies. You keep the species'
  standing and can still spot townsfolk. Fair Speech applies last.
- Knitting, Idle Mending and sun dances share a limit of half a heart every two seconds per player.
  Revenari can save half their normal kill heal for Idle Mending, up to 1½ hearts. Only actual healing
  spends the reserve. A dance, bed or an ally cannot refill it. A trial reset still restores the body.
- Only a swing can trigger fist, ambush or weapon effects from creation. Landing, goring and executing
  keep kill credit. A protected dismount has no impact to transfer. Extra fall height beyond the attack
  cap still increases the risk to the jumper.
- Kobold stealth and Stock Still use the stronger concealment. Heavy-footed raises detection range
  to 127.5% for moving Kobolds and 50% for anyone using Stock Still. A hit, including a ranged hit,
  interrupts both Stock Still and Play Dead for six seconds. A Kristari's glow still doubles range.
- A warded Kristari takes 37.5% of a hit covered by both defenses. A ward cannot discount Blood-fire.
  A grazer with Iron Stomach still pays half the usual sickness duration for meat and fish.

Run `python3 -B tools/skills/check_combinations.py` alongside `check_traits.py`. It checks each eligible price
against the union of all boon immunities, verifies distinct verbs and bounds random class choices.
Use the [matched trials](creation-playtests.md#combinations) for timing, equipment and group interactions.

The server sends prices, class substitutes and exclusions from `characters/trait_groups.json` with creation view v4.
A spared class flaw becomes its listed equal-value substitute, shown before creation. The chosen class flaw
is saved as `class_flaw`. Older saves retain their original class prices via `legacy_class_flaws`. Buying off
the class flaw works as before. Random class boons and Infernari turnings use the one-point pool.
Later level-up drafts keep their own prices.

- A boon or flaw **changes what you do**, not a number you carry.
- A flaw **bites every character that can take it**, from the first day. A species it would never bite is `spared` it and
  can't take it (a Myrmid can't be slowed, so it can't limp), so no point is free.
- A boon **stays worth its cost** through every act and works alone and in company.
- A cost is paid in the same place as the gain where it can be (overreach hurts the legs it runs on).

Boons are the feats table (`exile/feats/feats.json`); what each does is `exile/characters/feats.json` and code by id.

| Boon | What it does | Background |
|---|---|---|
| Iron Stomach | Ignore food poisoning and hunger from meals. Meat and fish still sicken Pipkin for half the usual time. | Hedge chemist |
| Night Eyes | See in the dark outdoors at night, whenever the moon is up. | Hexshot |
| Diver | See far under water, and hold your breath three times as long. | Relic hunter |
| Light Sleeper | Sleep with monsters near, and wake when one comes for you. | Vigilkeeper |
| Polyglot | Learn languages twice as fast, by ear and from books. | Hedge mage |
| Weatherwise | Sense storms a day ahead. Crouch to avoid blowing sand and blizzard chill. | Fisher |
| Sure-Footed | Never slip on ice, mud or wet stone. | Potholer |
| Thick Skin | Thorns, cactus and berry bushes don't hurt you, and brush and webs don't slow you. | Homesteader |
| Unshaken | Nothing makes you nauseous or blinds you. | Gunhand |
| Overreach | Keep sprinting on empty stamina, at the cost of hurting your legs. | Blood-oathed |
| Packrat | One more row of inventory. | Field engineer |
| Wayfinder | Crouch still to see a trail pointing to your bed. | Cartographer |
| Rally | Once a minute, your kill refills the stamina of every player within 12 blocks. | Chorister |
| Resonant Body | Lightning fills your Resonance without hurting you. Under open thunderclouds you gain 1 Resonance every 5 seconds. | Stormcaller |
| Barehanded | Bare fists deal 3 extra damage. Once every 4 seconds they also stagger a non-boss foe. | Pit fighter |
| Hardy Traveller | A night's sleep anywhere rests you as well as one at home. | Drifter |
| Last Stand | Once a day, a killing blow gives you 6 seconds on your feet, unhurt. Kill a foe in them and you live. | Sellsword |
| Hard Landing | Land on a foe during a harmful fall. You take half damage. They take the full hit plus 1 heart, up to 6 hearts. | Threadwalker |
| Stock Still | Crouch still to cut detection range to a tenth, or half if Heavy-footed. Dealing damage reveals you for 6 seconds. | Woodsman |
| Beast Friend | Wild animals never attack you unless you strike them first. | Skin-changer |
| Loyal Beasts | A tamed animal that would die goes home to your bed instead, once a day each. | Stockman |
| Flint Fingers | Crouch empty-handed to light campfires and candles. Punch a monster this way to set it alight every 8 seconds. | Smith's apprentice |
| Grudge | See the kind of foe that last killed you within 32 blocks. Before that, track the mob that just hurt you. | Spellsword |
| Sapper | Ignore your own explosions. Crouch to block another blast once every 20 seconds. | Garrison artificer |
| Death Grip | Keep your held item on death. Crouch holding an item to resist one knockback every 6 seconds. | Sexton |
| Magpie | Dropped items within 5 blocks fly to you. | Jeweller |
| Fire-Blooded | Fire hurts half as much. While burning, a melee hit lights a foe for 4 seconds, once every 6 seconds. | Ember acolyte |
| Arrow Catcher | With an empty hand, catch arrows from in front, one every 2 seconds. | Cloistered |
| Light Step | Pressure plates and tripwires don't feel you, and you never trample crops. | Footpad |
| Marked | Track the last creature you hit through walls for a minute within 48 blocks. Ranged hits count. | Bounty hunter |
| Ward of Faith | Halve magic damage. Kristari block a quarter of what gets through their own defense. Crouch still with a candle to clear wither or poison every 30 seconds. | Penitent |
| Road-hardened | Soul sand, honey and other dragging ground don't slow you. | Caravan guard |
| Stingproof | Bee stings never hurt you, and smoke never gives you lung sickness. | Beekeeper |
| Cat's Feet | Falls of up to 10 blocks never hurt you. | Burglar |
| Wader | Water doesn't slow you down. | Smuggler |
| Silver Tongue | Gain 20 town standing, capped at half a kin penalty. With Notorious, both standing effects cancel. Crouch with paper or a book and quill to spot townsfolk within 24 blocks. | Con artist |
| Quick Draw | Every 6 seconds, double a swing against a non-boss mob targeting someone else or nobody. Add fist bonuses afterward. | Highwayman |
| Hard-headed | Ignore falling blocks, anvils and dripstone. Hit a common monster while falling to launch it back every 10 seconds. | Stuntman |
| Always Room | You can eat when you're full. | Gourmand |
| Idle Mending | Stand still and unhurt for 10 seconds to heal half a heart every 2 seconds. Grendeli need food. Revenari spend healing saved from kills. | Layabout |
| Terrier | Crouch to spot vermin within 12 blocks through walls. One swing kills wild silverfish, endermites, rats and cave spiders, except bosses. | Ratcatcher |
| Shallow Grave | Rise near your death instead of a bed or anchor. Crouch on dirt or grass to see undead within 12 blocks. | Gravecheat |

**Sun Dial** points toward the last open sky. Crouch and look up underground, then turn to follow the sparks.
They show the direction until you stand, even through solid rock. Other selectable feats include
**Moon Calf** (see mobs hunting you at night within 8–16 blocks as the moon waxes),
**Weather Hair** (a two-second burst of speed when a creeper swells close by, once every 15 seconds) and
**Death Watch** (see up to four creatures or teammates under a quarter health within 16 blocks).

**Emergency food** restores calories without meal bonuses. Second Stomach gives 30 for greenery,
Bone Cracker gives 120 for a bone and Chewer gives 180 for leather or hides. Crouch to eat boots.
Bodies without hunger gain one dodge roll of stamina instead. Picky Eater still checks the last bite.

Flaws are `exile/characters/flaws.json`. Rootless, Claustrophobic and Thin-blooded share the same half-speed recovery floor.
Jumpy costs the same stamina as one dodge, including Agility savings. A missed attack or environmental damage cannot trigger it.
Sickly cannot fund a boon for species immune to infection, even if they have yet to learn Iron Stomach. A Gnawling's
Plague-bitten and Sickly both accelerate infection, so dress the wound promptly. Food poisoning starts immediately
and a restorative flask still cures it outright.

| Flaw | What it does | Spares | Backgrounds |
|---|---|---|---|
| Burn-scarred | Once alight, you burn until you reach water or crouch for 2 seconds. | Cinderborn, Mosskin | Ember acolyte, Smith's apprentice |
| Weak lungs | Your stamina takes twice as long to start refilling, and lung sickness sets in twice as fast. | nobody | Hedge chemist, Potholer |
| Thin-blooded | At half health or less, stamina refills at half speed. Resonance sickness sets in twice as fast. | nobody | Spellsword, Hedge mage, Gravecheat |
| Glass bones | A fall that hurts you slows you for 15 seconds. | Myrmid | Hexshot, Jeweller, Stuntman |
| Sickly | Untreated wounds get infected twice as fast. Food poisoning lasts twice as long. | Wrought, Graven | Sexton, Ratcatcher |
| Nearsighted | You can't see past 48 blocks, except through a spyglass. | nobody | Field engineer, Layabout |
| Picky eater | You won't eat the same food twice in a row. | Barrowkin | Homesteader, Gourmand |
| Notorious | Lose 20 town standing. Silver Tongue cancels this penalty. | nobody | Relic hunter, Skin-changer, Burglar |
| Heavy-footed | Foes notice you from 50% farther away, or about 28% farther if you are a Kobold. Stock Still only halves their range. | Capran | Blood-oathed, Stockman, Highwayman |
| Rootless | A bed brings you back once per sleep. Stamina refills at half speed while moving under cover. | nobody | Drifter, Caravan guard |
| Powder-deaf | You can't hear foes more than 8 blocks away. | nobody | Gunhand, Garrison artificer |
| Soft hands | A minute of digging or chopping blisters your hands. You work at half speed until they rest 20 seconds. | nobody | Chorister |
| Claustrophobic | In tunnels less than 3 blocks wide your stamina refills at half speed. Crouch still to catch your breath. | nobody | Woodsman, Fisher, Smuggler |
| Old wound | Rain and snow make you limp. The limp worsens if the weather already slows you. | Myrmid | Pit fighter, Bounty hunter |
| Butterfingers | Hits of 3 hearts or more knock your held item loose or cost a roll of stamina if empty-handed. Once every 10 seconds. | Possumkin | Sellsword, Unremembered |
| Afraid of the dark | In near darkness you are slow and weak. | nobody | Vigilkeeper, Penitent |
| Squeamish | Killing an animal up close leaves you sick and weak for 10 seconds. | nobody | Cloistered, Con artist |
| Jumpy | You hear phantom foes. Once every 20 seconds a foe's hit costs a dodge roll's stamina. Crouch to brace. | nobody | Footpad, Stormcaller, Beekeeper |
| Queasy | Riding makes you weak, and slow for 10 seconds after you step off. | nobody | Threadwalker |
| Vertigo | At the edge of a drop of 10 blocks or more, you can only creep. | Myrmid | Cartographer |

**Shallow Grave** (Ian, 11 Dec 2026: "When you die, you respawn within 32 blocks of where you died. You can't set
your respawn point"). The body rises on the nearest safe ground 6 to 32 blocks from the death, in the death's
dimension, then nearer in if nothing further out will do; rooted earth breaking and a few souls mark the spot. With
nowhere to stand (a lava sea, the void with no ground in reach) the pod takes the body as usual. A bed or anchor takes
no spawn (a wisp of souls leaves it), but sleeping in your bed still **claims the house as your home** (Houses), and
Wayfinder and Loyal Beasts find the home's bed. **Every death still counts an Iteration** on the pod's panel; only the
pod's wake is skipped. Taken with Rootless, the grave holds once: sleep a night before the next death. A lich's
phylactery and a sleeper's own landing still win. Code: `BoonVerbs` (shallow grave), `CryoWake.respawned`.

`python3 tools/skills/check_traits.py` checks that species, backgrounds, boons, flaws, icons and code agree.

### Dialogue tags

Ian, 3 Dec 2026: "Players should have a handful of "dialogue" tags based on their race, class, and background traits
they pick in character creation that can be keyed off of in conversations (a la baldurs gate 3)."

A character carries a handful of tags (four to seven) from its sheet: its species', its class's (the background's group),
its background's, and a few shared ones. Conversations test them to offer a line or a reply only to some, and a reply a
tag opened is labelled with it, as in Baldur's Gate 3: **[Soldier] Who drills the watch here?** The creation sheet's
character sheet shows the draft's tags as a row of pictures (each the picture of the pick that gives it, the tag's name
and that pick on hover), changing as the species and background do, and the Ledger's Self page shows the awake
character's under the portrait (#2116; `CreationView.tags`, `Draft.tags`, `CharacterTags.shown`). Ticket: #2114.

The table is `exile/characters/dialogue_tags.json`: each tag has an id, a name (its label) and the picks that give it,
any one being enough: `species`, `group`, `background`, `boon`, `flaw`. A shared tag lets talk key off an idea, not a list.

| Tag | Given by |
|---|---|
| one per species (40) | that species |
| one per class group: Warrior, Zealot, Spellblade, Mage, Adventurer, Tradesfolk, Rogue, Oddball | the background's group |
| one per class (42) | that class (the data's background) |
| one per background (15) | that background (the data's origin, key `origin`) |
| Beastfolk | Grimalkin, Aerieborn, Marshling, Aurochs, Coilkin, Drakekin, Mantlefolk, Crustfolk, Myrmid, Scentfolk, Shellback, Floekin, Capran, Ursan, Gnawling, Possumkin, Ringtail |
| Undying | Barrowkin, Gravewoken |
| Stranger | the six faction races (Deep One, Kobold, Umvuthana, Piglin, Endling, Illager) |
| Seafolk | Tidekin, Deep One, the Fisher and Smuggler, and the Deckhand background |
| Arcane | Mages and Spellblades, Shardborn, Smokeborn |
| Soldier | Sellsword, Gunhand, Garrison artificer, Spellsword, and the Veteran and Deserter backgrounds |
| Faithful | Chorister, Ember acolyte, Blood-oathed, Vigilkeeper, Cloistered, Penitent, and the Temple novice background |
| Scholar | Hedge mage, Hedge chemist, Cartographer, Relic hunter, and the Archivist and Temple novice backgrounds |
| Outlaw | Footpad, Sexton, Skin-changer, Burglar, Smuggler, Con artist, Highwayman, and the Urchin and Convict backgrounds |
| Outlander | Woodsman, Fisher, Stockman, Drifter, Potholer, Caravan guard, and the Hill-born and Stablehand backgrounds |
| Linguist | the Polyglot boon |
| Notorious | the Notorious flaw (gone once it is bought off) |

A new human Sellsword carries Human, Warrior, Sellsword and Soldier, with Butterfingers as its class flaw. A Kobold Fisher carries Kobold, Stranger,
Adventurer, Fisher, Seafolk and Outlander.

**A test is one line** (`TagGate`): terms separated by spaces must all hold; `a|b` is any of them; `!a` is none of them.
`"mage|zealot !notorious"` opens for a mage or a zealot who isn't notorious. The label names the first tag of the first
term the character carries.

**Townsfolk** (`exile_commons` `exile/talk/tagged.json`, `TaggedTalk`):

- `greet`: a line for your kind or calling, said on first meeting (they hold no feeling toward you yet) and one time in
  four after. Eight today: Stranger, Undying, Notorious, Beastfolk, Arcane, Soldier, Faithful, Seafolk.
- `asks`: a reply only your kind can make, labelled with its tag, answered once by each person. A `rapport` ask warms
  that person to you (+3, `Relationship.Event.RAPPORT`), so a Stranger who names how their people are spoken of can
  start to win a town over one person at a time. Fifteen today, each for the trades it fits (`who`, none for anyone);
  a box shows at most two.

**For other talk** (Exile Core `CharacterTags`): `of(player)`, `has(player, tag)`, `test(player, line)`;
`fact(player, "tag:<line>")` answers a talk fact, for dialogue trees' `if`/`unless`; `label(player, line, text)` and
`labelByFacts(player, facts, text)` put the tag in front of a reply. Dialogue trees (`exile/dialogue/*.json`, #2118) take `tag:<test>` as
a fact in `if` and `unless`, and label the answer it opens: the Caretaker offers a Tradesfolk "[Tradesfolk] Hold still. I
can mend that." and a Wrought "[Wrought] The artificers made my people too." Skald quests read them as the fact `player.tag <gate>` (`when player.tag soldier`), which `CharacterTags.test` answers; the compiler checks each gate names tags in the table (`tools/skald/src/vocab/realm.ts`, #2121). The Exile AI writer's fact sheet carries the reader's tags when it is built (#1656). Tags are read fresh each time, so a flaw bought off
or a boon woken later shows at once.

`python3 tools/skills/check_traits.py` checks the table against the species, groups, backgrounds, boons and flaws, that
every species and background gives a tag, and that every townsfolk line names known tags, trades and lang keys.

## Wherever you are shown

A player is shown as their character: the look they built (body, boxes, species build) and the name they chose (Ian,
2 Dec 2026: "obituary and any other surfaces should show my character as rendered; with the name I chose").

- **Without the entity**: the server tells every client each online account's face (`CharacterNet.Faces`: name, species,
  look) at login and at every wake, so `KnownFaces` draws the tab list, chat heads, player heads and any skin asked for
  by account (`PlayerInfo#getSkin`, `SkinManager#getInsecureSkin`) in the character's look. The creation sheet's own
  skin is still the account's.
- **Stand-ins**: a client player made for a screen takes its account's face as it is made, so every layer draws it.
- **The dead**: a GraveStone death keeps the character's `Likeness` (name, species, look, vanity), so its obituary,
  grave and skull show who died, as they looked then. A death from before that shows the account's character now
  in the obituary.
- **Names**: the nameplate, chat and death messages (`NameFormat`); signed books; maker's marks, chronicle lines,
  memorials, storied items, discoveries and town charters (`Characters.name`); other mods' books, letters, codices,
  safes and parcels (Exile Compat's `names.ChosenNameMixin`, display uses only); NeoVitae's bound items, teleposer
  focuses and demon lanterns (bound to the character, and their soul network is the character's: Exile Compat's
  `vitae.*`, #2841),
  Botania's relic line, Jade's owner line (`names.OwnerNameMixin`, the account's last name when the owner is offline)
  and Monster Expansion's party and quest chat. The tab list keeps the account in grey after the name; commands, logs
  and anything a mod compares by name keep the account's. A name a player types into another mod reaches either name
  (`names.TypedNameMixin`, `ChosenNames`): a Supplementaries present's recipient, a Create Mobile Packages address, a
  name on an Immersive Engineering turret's list. What those mods write down themselves (a present's sender, a turret's
  owner) stays the account's, since they compare it. A grave's skull shows the character's face and its look's boxes
  on the head: horns, ears, snouts, hair over the crown (#2840; `GraveSkullMixin`, `HeadBoxes`, `WornMesh.drawBone`).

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
- **sickness**: a multiplier on exposure or untreated wound time. For instant food poisoning it scales duration instead. Zero grants immunity.
- **damage**: a scale by damage type id or `#tag`; 0 cancels it.
- **verbs**: named behaviours with code of their own. `CharacterVerbs` lists every id with what it does and runs the
  once-a-second ones; `BodyVerbs` holds what a body takes and mends by, `StrikeVerbs` the ones of a fight, `BareBody`
  the armour that doesn't fit (`bare_head`, `bare_chest`, `bare_legs`, `bare_feet`), `PeopleVerbs` the peoples' newer
  ones, `BoonVerbs` the boons' and `FlawVerbs` the flaws'; `client/CharacterSenses` is what a character sees and hears. A character's verbs are synced to
  its client; code anywhere asks `Characters.has(player, verb)`.
- **trait_points**: extra points on the creation sheet.

The Ledger's Body page draws each species' plate from its form in the look kit (ears, horns, back, tail and hair, and
its build when it has no plan of its own), so the figure wears what the body in the world wears: after
`tools/skins/sleepers.py`, run `tools/gui/body_plates.py` (`--check` fails on a stale plate, a form it can't find or a
part it has no drawing for). The same run shrinks each plate's body to the HUD's 16 x 27 limb figure
(`hud_figures.json`, read by `body/client/HudFigure`, #1759), so the HUD draws each species in its own shape, limbs over
wings and tails so every part shows its health; `--check` also fails on a species with no HUD figure. A plan there is
only for a body a build can't describe (coils, tentacles, a scale of its own). Name any parts that aren't a person's (`exile_core.body.part.<part>.<species>`).

A species also takes `kin` (an Exile Legends faction id) and `regard` (`{"townsfolk": -25, "<faction id>": 10}`)
(§ Prejudice), and `recommended` (background ids, § Backgrounds); all optional.

A flaw also takes `spares` (species ids that can't take it), and a background `boon` (a feat id; none: two are drawn) and
`flaw`. Feats get their levers and verbs from `exile/characters/feats.json`; `weatherwise`, `sure_footed` and `overreach`
are asked for by feat id where they act.

## API for other mods

- `Characters.id(player)`: key anything kept per character by this, not `getUUID()`; `Characters.idOf(entity)` for
  an entity that may be a player.
- `Characters.awake(server, id)`: the online player playing that character, or null (asleep or offline).
- `Characters.is(player, id)`, `Characters.account(server, id)`: compare with a stored id; the account it belongs to.
- `Characters.keepWithAccount(attachmentId)`: an attachment that stays with the account across swaps.
- `SleeperWokeEvent`: after a wake or a new character (`fresh`).
- `Characters.sicknessScale(player, sickness)`, `Characters.effects(player)`: the character's levers.
- `Homes.of(server, id)`: a character's home (key, name, dimension, x, z), awake or asleep; `Homes.register(Source)`
  adds places to offer (each a `Folk.Place` with its folk).
- `Characters.species(player)`, `Characters.species(server, id)` (awake or asleep), `Characters.kin(player)`,
  `Characters.regard(server, id, people)`: the character's species, kin faction and first impression on a people.
- `Sleepers.awaitingCreation(player)`: the body waits for its first sheet; hold first-login scenes until it's done.
- `Characters.handOverAt(HandOverPlace)`: ties hand-over to a place (Exile Frontier registers the pods);
  `Characters.openRegister(player)` opens the register from it.

## Settings

- `slots` in `<world>/serverconfig/exile_core-characters-server.toml` (`[characters]`, 1 to 8, default 3; Ian,
  2026-12-02): character slots per player on that world or server, shown at the door and in the Wake Hall's
  register. Lowering it never deletes a character; it only stops new ones. (It was the `exileSleepers` gamerule.)

## Limits

- No boot or GameTest has run yet; the checks for the second sixteen, the kits, the ★, and the boons and flaws are listed on
  #1645.
- The Look and Clothes pages, the boxes and the clothes are built and unit tested but have not been seen in the game
  (#1645).
- The awake sleeper can change its look from its row in the pod register (or the pause-menu register where there are no pods); Done saves it, Cancel leaves it unchanged. The first-person arm shows the look but not a sleeve.
- The register lists sleepers by name; it doesn't show their figures (the world and server lists do, #1844).
- The door's slots (#1844) are built but not yet seen in a client; the checks are on the issue.
- Third-party mods that key data by account UUID share it across sleepers; ours key ownership, standing and skill
  credit by `Characters.id`.
