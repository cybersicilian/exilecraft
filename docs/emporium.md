# Rhev Boul's Emporium of Mystical Supplies and Sundries

Ian, 2026-12-04: "a magical store that can appear through any door randomly on occasion. Rhev Boul is a foul little
gremlin who is a quick talking, quick dealing store keeper with all sorts of anachronistic and bizarre knickknacks
with peculiar and occasionally useful properties."

Status (2026-12-04): **built, compiled and unit-tested, not yet seen in a client.** Code in Exile Legends,
`emporium/`; data in `data/exile_legends/exile/emporium/` and `exile/scenes/rhev_boul_intro.json`.

## How it plays

1. **A door may be his.** Opening any closed door you can open by hand (any wood, any mod's) may, by chance (2%, four
   times that within 32 blocks of a lawn flamingo), open it on the Emporium instead. A shop bell rings behind it, light
   leaks round its edges, and Rhev calls through it.
2. **Walk through** while it stands open and you're inside: one cramped room, walled in shelves and junk, a counter
   across the back with Rhev standing on a crate behind it. Anyone can follow you in while the door is his.
3. **The first time** each player comes in, Rhev's intro plays (§ The intro).
4. **Use Rhev** to open the shop window: a dozen lots of random junk, one of his curios, all one of a kind, priced in
   the pack's coins.
5. **Open the shop's own door** to leave: you come back out in front of the door you came through, facing away.
6. **The door stays his until everyone has left.** Then it's an ordinary door for good. If nobody goes in, it closes
   after a day.

## The door rules (Ian's)

Ian, 2026-12-04: "he can never appear behind the same door twice, nor twice in a row within 4 chunks of each other,
nor twice at the same time, nor twice within an in-game week, and when he appears for one player, his door remains
open until everyone leaves his store."

| Rule | Where |
| --- | --- |
| Never the same door twice (by the door's lower block, for ever) | `DoorRules.check`, `EmporiumData.used` |
| Never within 4 chunks (either axis) of the last door, in the same dimension | `DoorRules.tooClose` |
| Never two at once: one shop, open behind one door | `DoorRules.check` (`OPEN_NOW`) |
| Never twice within 7 calendar days of the last opening | `DoorRules.WEEK` |
| Open until the last shopper leaves (logging out or dying inside counts as leaving) | `EmporiumVisits.keepShop` |

The rules are in code, not data: they're Ian's, not tuning. Tested in `EmporiumRulesTest`.

## His stock: random junk

Ian, 2026-12-04, asked which curios to stock: "a vast variety of random crap a la Terraria's Traveling Merchant, or
other randomly generated loot (imagine a dirt block with Infinity on it, as a comedic example)", and of the useful
ones, "nothing strictly overtly useful".

- **The pool** is every obtainable item and block in the progression ledger (rows kept as keep, recipe, gate, hook,
  loot, retag or worldgen, with a numeric act), about 10,500 of them. `tools/emporium/pool.py` writes it to
  `exile/emporium/pool.json`; run it after ledger changes (`--check` says when it is stale). The stock filter in oddments.json
  keeps beads and piles, boss cores, first-kill keys, resource seeds, crop grist, cruxes and diamond factory
  parts out of the draw.
  Heirloom finds still read the full act table. Items marked cut are refused when the offer is built.
- **A visit's lots** (`Oddments.roll`): twelve distinct items up to the act of the player who brought the shop, with a
  15% chance that one is from the act after theirs (a soft gate, never further).
- **Quirks**, each by chance (`oddments.json`): an enchantment that has no business there, at level 1 to 7 (Infinity
  III on dirt; Feather Falling on a fish; the curses too, never Mending), sometimes two; a grand name ("Gerald's
  Second-Best Torch", "Cobblestone 2: The Sequel", "Ye Olde Bread"); a line on where it came from ("Found in a year
  that hasn't happened yet."); an odd stack size (7, 13, 42).
- **Knacks** (Ian, 2026-12-05): 30% of lots carry +1 to +5 levels in one skill while held or worn, any of the 163
  skills, niche ones included (+4 Hugging on a fish; a dirt block of +2 Getting Lost). Like the affixes, they raise only
  the skill's flat bonus and carry it past 99 ([progression/skill-levels.md](progression/skill-levels.md)). Rhev is
  where the odd skills' bonus levels come from; the affixes cover the 30 core skills. A knack costs half again, plus a
  tenth per level. `knack_chance`, `max_knack_levels` and an optional `skills` list in `oddments.json`.
- **Prices**: what a town would pay for it (`ShopValues.appraise`) times Rhev's markup (3), plus half again for each
  enchantment and for a name; what no town buys costs 8 copper × 3^act before the markup; never under 5 copper. Paid
  in garnet, topaz and sapphire beads, the change in the next bead down.
- Every lot is one sale. A new visit brings a new heap.

An enchantment does work where vanilla lets it (Sharpness V on a stick hits harder), so now and then a lot is useful.
That's the "occasionally useful" in Ian's brief; nothing is designed to be.

## His curios

Sold only by Rhev, one a visit, 450 copper (4 topaz 50 garnet). Ian kept three of the first list:

| Curio | Its one verb | Code |
| --- | --- | --- |
| **Lawn Flamingo** (block) | Rhev's door is four times likelier within 32 blocks of one | `Curios.LawnFlamingoBlock` |
| **Disco Ball** (block, hangs from a ceiling) | Use it to set it turning: coloured light, townsfolk within 12 blocks dance, and their town's mood is +5 the next day | `Curios.DiscoBallBlock`, `MoodModifiers` |
| **Kazoo** (item) | Play it and the farm animals within 12 blocks follow you for 30 seconds | `Curios.KazooItem` |

Declined from the first list (2026-12-04): Magic 8-Ball, Fortune Cookie, Clockwork Mouse, Rubber Duck, Mood Ring, Joy
Buzzer, Price-Tag Monocle, "PAID" Stamp, Wind-up Alarm Clock, Lava Lamp, Snow Globe, Bubble Wand, Pogo Stick. More
curios go in `settings.json`'s `curios` list; each needs one verb and nothing overtly useful.

## Rhev Boul

A foul little gremlin, a block tall, on a crate behind his counter. Quick talker: a line when you come in, when you
open the shop, when you buy (one time in three), when he's sold out (`message.exile_legends.rhev.*`). He never moves
from behind his counter.

- **Nothing hurts him in his shop.** Hit him and he throws you out, and his door won't let you in for 90 days (a
  season); you can still find it, and others can still bring you to it, but he won't have you (`EmporiumVisits.struck`).
- **Banned players** don't roll his door at all, and are turned away at a door someone else brought.
- **His look**: his own model (`RhevModel`, vanilla `LayerDefinition`, about a block tall: big head, huge ears, long nose, pocketed waistcoat) and a code-painted skin (`tools/emporium/rhev_skin.py`), with an idle fidget (ears twitch, nose sniffs, arms shift). Not yet booted; open: a ChatGPT concept-drawn skin, a GeckoLib rebuild, and a real beat-3 pop-up animation (#2274).

## The intro

Ian, 2026-12-04: "rhev boul needs an intro cutscene". `exile/scenes/rhev_boul_intro.json`, played through Exile
Core's scenes (`Scenes.playWhenSafe`), once per player (`"seen": 0`), the first time they walk in and as soon as he
is behind his counter. Six seconds at 120 bpm: a slow look along the cluttered shelves from the doorway; a hard cut to
the counter top as he pops up with a slam; a push in on his face as the name card stamps, **Rhev Boul, Purveyor of
Sundries**, in the boss-intro style (thick bars), a Borderlands character card played for laughs; a wide of the
shop; back to the player's eyes. Then he says one of his intro lines.

## The room

`exile_legends:emporium`, a void dimension of its own (fixed night, low light). One room for every visit, built once
in code (`EmporiumRoom`) at the origin: 11 by 9, 4 high; walls of bookshelves, chiseled bookshelves and barrels; a
checkered floor and a red runner; a counter of barrels across the back; hanging lanterns, candles, a skull, cobwebs
in the corners, a cauldron, a lectern, a bell, a jukebox, a decorated pot. Nobody but a creative player breaks or
places anything in it.

## Testing

- `/legends emporium status` (ops): open or closed, the last door and day, when it may next open, doors used,
  flamingos, bans.
- `/legends emporium open` (ops): opens the shop behind the door you're looking at, past the week and the dice (it
  still won't open a second one at once). The door counts as used.
- Unit tests: `mods/exile-legends/src/test/.../emporium/EmporiumRulesTest.java`.

## Settings (`exile/emporium/settings.json`)

`chance_per_door` 0.02, `flamingo_factor` 4, `flamingo_range` 32, `first_act` 1, `ban_days` 90, `markup` 3,
`floor_copper` 5, `curios_per_visit` 1, `curio_copper` 450, `curios`. Quirk tables in `oddments.json`.

## Defaults taken (Ian skipped these cards)

- **Payment: coins only**, at stiff prices. Odd bargains (a week of a skill's XP, a tooth, your shadow) were offered
  and skipped.
- **Robbing him: thrown out and banned for a season.** He can't be hurt or pickpocketed in his shop.
- **First act: 1.** Not in the first hour.

## Open work

- Rhev's own model and skin (GeckoLib, by the 3D-model rules): issue in HANDOFF.
- Seen in a client: the room, the door glow, the intro's framing, the shop window's prices.
- A block texture for the disco ball's mirror tiles (it wears its icon's cut-out for now).

## Reuse

`DoorRules` and `Oddments` have no Minecraft types. `Oddments` is a general "random junk with quirks" roller: any
other seller of oddities (a fence's back room, a shipwreck's hold) can take its tables. The door hook is general
too: a door that leads somewhere else for a while, with rules about which door.
