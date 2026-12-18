# Accessory catalogue: wings, grappling hooks, jetpacks, and what comes next

Ian, 2026-12-18: "we're going to need to go through Terraria's accessories and other games accessories and use those
as inspirations for items. Wings, grappling hooks, and jetpacks are all necessaries". This page is that pass: what the
pack already wears, the three families built for it, and the pieces from other games proposed next. How slots, affixes
and combinations work is [accessories.md](accessories.md); boss keepsakes are [bosses/spoils.md](bosses/spoils.md).

## What the pack already had

| Terraria's kind | In the pack before this pass | Gap |
|---|---|---|
| Boots, jumps, bottles, balloons, horseshoes | Artifacts (45) and Terra Curio (24 kept) in the pool, 33 combinations on the stump | none |
| Info gadgets and their fusions | Terra Curio's watches, meters and radar; the Dead-Reckoning Fob and Artificer's Codex chains | none |
| Shields, immunity charms | Crownguard Shield chain, Antidote Vessel, Guardian's Locket chain | none |
| Class accessories | Weighted Pommel, Challenge Gorget, Fletcher's Satchel, Knife Bandolier (#2985) | magic and summoning have none of their own yet (below) |
| Boss accessories | 32 keepsakes, one a boss ([#3594](https://github.com/cybersicilian/exilecraft/issues/3594)): designed, not yet items | the other thread's |
| **Wings** | one road: Tinkers wings from the wing membrane, Act 8 (the Orrery Gimbal gives a pair at Act 5); the paraglider is held, not worn | **no family, nothing before Act 5** |
| **Grappling hooks** | one: ParCool's hook, opened at Agility 60 | **no family, no verbs** |
| **Jetpacks** | one: Create Jetpack's hover pack, Act 4, capped 8 blocks up; every other mod's pack cut | **no family** |

The full row-by-row audit of Terraria, Calamity, Thorium and the rest is
[progression/terraria/player-power.md](progression/terraria/player-power.md); it called wings, hooks and flight
"covered" by those single items. Ian's word above overrules that: each is a family now.

## The three families

Seventeen Exile Core items (`gadget/Gadgets`), one verb a piece, no two alike. A family's shared behaviour is in its
heading; climb speed, reach and the like rise with the act as that act's grade, and are not the verb.

- **Wings** go on the back (fly or carry: they take the pack's place). Hold jump in the air to climb while stamina
  lasts, then keep it held to glide down. A glide forgets the fall. They are not elytra: no speed gliding, no rockets.
- **Jetpacks** go on the back too, and are fed where wings run on breath. The fuel bar is on the item; an empty pack
  takes one piece of its fuel from the bag by itself.
- **Grappling hooks** are held in either hand, so a weapon stays in the other. Use throws the line, which holds at once
  where you look; use again lets go. Reach is half the hook's own at Agility 1, full at 50, half again more at 99
  (`AgilityRules.grappleReach`, the rule ParCool's hook already followed).

<!-- gadgets:begin -->
### Wings

| Piece | Act | Its verb | Climb, blocks a second | Stamina a second | Made of | After |
|---|---|---|---|---|---|---|
| Waxwing Pinions (`exile_core:waxwing_pinions`) | 2 | The plain pair: climbs and glides, nothing more | 5.2 | 34 | Feathers and honeycomb on a stick frame | Terraria's first wings; Icarus |
| Duskmoth Wings (`exile_core:duskmoth_wings`) | 3 | In the dark, a climb costs half the stamina | 5.6 | 32 | Phantom membrane strung on a stick frame | Hollow Knight's Mothwing Cloak |
| Samara Wings (`exile_core:samara_wings`) | 3 | No fall harms you, wings spread or not | 5.6 | 32 | Leaves strung on a stick frame | Terraria's Leaf Wings; the Deku Leaf |
| Cavebat Wings (`exile_core:cavebat_wings`) | 4 | Sneak in the air to hang in place | 6 | 30 | Leather on bone fingers, with a steel pin | Terraria's hovering wings |
| Cinder Wings (`exile_core:cinder_wings`) | 5 | Each beat sheds sparks: foes up to 5 blocks under you catch fire | 6.4 | 28 | Blaze rods and feathers around magma cream, on cobalt | Terraria's Flame Wings; Hades' Daedalus boons |
| Petrel Wings (`exile_core:petrel_wings`) | 6 | In rain or storm, a climb costs no stamina | 6.8 | 26 | Feathers on a nautilus shell and prismarine | Terraria's Fishron Wings |
| Dragonfly Wings (`exile_core:dragonfly_wings`) | 7 | A climb drives you the way you look, not straight up | 7.6 | 24 | Amethyst panes on a nickel harness | Terraria's dash wings; Celeste's dash |
| Aurora Wings (`exile_core:aurora_wings`) | 9 | A glide rests you: stamina comes back on the wing | 8.4 | 20 | A wing membrane, amethyst and an echo shard on platinum | Terraria's endgame wings |

### Jetpacks

| Piece | Act | Its verb | Thrust, blocks a second | One piece of fuel gives | Made of | After |
|---|---|---|---|---|---|---|
| Kettle Pack (`exile_core:kettle_pack`) | 3 | Hold jump in the air to rise on steam. It burns coal or charcoal from your bag | 7.2 | 8 s | A copper boiler round a bucket, on leather, with bronze jets | Terraria's Jetpack; Create's backtank |
| Powder Harness (`exile_core:powder_harness`) | 5 | Jump in the air for one blast upward. Each blast takes one gunpowder from your bag | 25 (one blast) | 1 blast | Two steel tubes on a leather harness, primed with gunpowder | Terraria's Rocket Boots; Team Fortress 2's rocket jump |
| Arc Pack (`exile_core:arc_pack`) | 7 | Hold jump in the air to fly the way you look. It draws on the charge cells you carry | 12.4 | 3 s | A charge cell and a redstone block cased in nickel | Tribes' and Titanfall's jump kits |

### Grappling hooks

| Piece | Act | Its verb | Reach at Agility 50 | Draws at, blocks a second | Made of | After |
|---|---|---|---|---|---|---|
| Hemp Grapnel (`exile_core:hemp_grapnel`) | 1 | It draws you to where it holds and hangs you there. Jump lets go | 12 | 11 | Three iron prongs on string | Terraria's Grappling Hook; Zelda's Hookshot |
| Silk Line (`exile_core:silk_line`) | 3 | The line keeps its length: you swing on it. Jump lets go with your speed | 16 |  | An iron hook on a long coil of string | Worms' Ninja Rope; Spider-Man |
| Barbed Grapnel (`exile_core:barbed_grapnel`) | 4 | It bites creatures too: small ones are drawn to you, and you to large ones | 16 | 14 | A steel head with flint barbs, on string | Zelda's Hookshot; Just Cause's grapple |
| Sinew Sling (`exile_core:sinew_sling`) | 5 | It flings you toward where it holds and lets go as you pass | 18 | 30 | An iron hook on a band of leather and slime | Terraria's Slime Hook; Titanfall's grapple |
| Reel Winch (`exile_core:reel_winch`) | 6 | A winch: jump winds in, sneak pays out, and you hang where you stop. Use lets go | 24 | 6 | A brass drum wound with chain, and an iron hook | Deep Rock Galactic's zipline and grapple; Sekiro |
| Void Anchor (`exile_core:void_anchor`) | 8 | It holds in open air at the end of its reach | 24 | 18 | Ender pearls on a platinum anchor, on string | Terraria's Static Hook and Anti-Gravity Hook |
<!-- gadgets:end -->

Names follow #2181: verbs and shapes from other games, never their names.

### How they are built

| Part | Where | What it holds |
|---|---|---|
| The rules | `libs/exile-rules/.../gadget/Wings.java`, `Jetpacks.java`, `Hooks.java` | every number and each verb's motion, as pure functions (`GadgetTest`, 13 cases) |
| The items | `mods/exile-core/.../gadget/` | `Gadgets` registers one item a row of the rules; `Aloft` is the server's side of wings and packs (stamina, fuel, falls, sparks), `Lines` of hooks (where a throw holds, when it breaks) |
| The wearer's client | `gadget/client/AloftClient`, `LineClient` | moves the local player by the rules and tells the server what it does; draws every line in sight |
| Words and recipes | `tools/accessories/gadgets.py` | names, tooltip lines, recipes, tags, ledger rows and the tables above (`--check` in CI) |
| Sprites | `tools/textures/item_drafts/gadgets_01_*` | the sheet's prompt and ramps; not drawn yet (ChatGPT's quota was spent on 2026-12-18), so each piece shows a vanilla stand-in (`STANDIN` in `gadgets.py`, #3597) |

A new piece is a row in its rules file with a new `Verb`, the verb's case in `step` or in `Aloft`/`Lines`, a row in
`gadgets.py` and a cell on a sprite sheet.

### What this changes, and what it leaves

| Thing | Call | Why |
|---|---|---|
| Tinkers wings (wing membrane, Act 8) | kept | They are the elytra: speed gliding and rockets. These wings climb and float, as Terraria's do. Aurora Wings are made from a membrane |
| Create Jetpack's hover pack (Act 4) | kept | Hovering in place to build is its verb; none of the three packs hovers |
| ParCool's grappling hook (Agility 60) | **Ian's call** ([#3598](https://github.com/cybersicilian/exilecraft/issues/3598)) | Rule 1 says one mod per job, and the Hemp Grapnel does its job at Act 2. Recommended: cut ParCool's item and keep its Agility reach rule, which the family uses |
| Sail-Wings, the Iron Harrier's keepsake | needs a new verb (#3594, #3600) | "Climb when you flap, each beat costs stamina" is now what every pair does |
| "Powered gear cut" (audit, 2026-11-28) | overruled for packs | Ian's word above. The Arc Pack runs on charge cells, the ammunition the pack's guns already carry |

## Proposed next, from other games

Not built. Each is one verb the pack has no accessory for today, leaning on a system we already have. Ian picks.

| Piece | Its verb | After | Leans on |
|---|---|---|---|
| Hobnail Stompers | Land on a foe: it takes your fall and you don't | Mario, Spelunky's spike shoes | fall damage |
| Coil-Spring Greaves | Hold sneak to coil; let go to leap, higher the longer you held | Castlevania's gravity boots | stamina |
| Blast Boots | Your own blasts throw you but don't harm you | Team Fortress 2's Gunboats | explosives, the Powder Harness |
| Fallclimber's Fins | Swim up falling water | Breath of the Wild's Zora armour | Welkin falls, streams |
| Stride-Air Soles | Walk on air for a second and a half off a ledge | Ocarina's Hover Boots | none |
| Spinneret Belt | Sneak in the air to spin a web floor under you; it frays in 20 seconds | Deep Rock Galactic's platform gun | none |
| Pitcher's Mitt | What you throw flies flat and half again as far | Spelunky | Throwing, `AimSpread` |
| Aegis Phylactery | A blow drains your mana before your health | Path of Exile's Mind over Matter | `vitals` pools |
| Bloodletter's Cuff | Out of mana, a spell is paid for in health | Path of Exile's Blood Magic | `vitals` pools |
| Mender's Cap | Stand still two seconds and you and allies near you mend | Risk of Rain 2's Bustling Fungus | body, limbs |
| Mourner's Mask | A foe you kill rises to fight for you for 20 seconds | Risk of Rain 2's Happiest Mask | Summoning's warband cap |
| Dancer's Charm | The less you carry, the faster you swing | Elden Ring's Blue Dancer Charm | `CarryWeight` |
| Flank Bracer | Blows from the front harm less, blows from behind more | Hades' Myrmidon Bracer | none |
| Hearth Pebble | A stone that holds what it sat by: warm from a fire, cold from snow, for five minutes | Don't Starve's Thermal Stone | body temperature |
| Tracker's Nosegay | Fresh tracks and scent trails show to you | Majora's Mask of Scents | `hunt` |
| Listener's Earring | Speech in a tongue you don't know reads half clear | Majora's Mask of Truth | `tongue`, conlangs |
| Worn flask | A flask in the pool drinks one charge by itself at its trigger | Terraria's Mana Flower (the audit's own proposal) | alchemy flasks |

## Open

- [#3597](https://github.com/cybersicilian/exilecraft/issues/3597): wings and packs drawn on the wearer's back (they
  show only as their icon today), and a rope with body in place of the line.
- [#3598](https://github.com/cybersicilian/exilecraft/issues/3598): ParCool's hook against the family (Ian's call).
- [#3599](https://github.com/cybersicilian/exilecraft/issues/3599): the proposals above, by Ian's pick.
- [#3600](https://github.com/cybersicilian/exilecraft/issues/3600): combinations, loot and research for the
  seventeen (they are crafted only; `gen_research.py` has not been re-run for them).
