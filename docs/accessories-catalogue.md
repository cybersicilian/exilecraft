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
  (`AgilityRules.grappleReach`, the rule the pack's old hooks followed).

<!-- gadgets:begin -->
### Wings

| Piece | Act | Its verb | Climb, blocks a second | Stamina a second | Made of | After |
|---|---|---|---|---|---|---|
| Waxwing Pinions (`exile_core:waxwing_pinions`) | 2 | The plain pair: climbs and glides, nothing more | 5.2 | 34 | Feathers sealed with Beeswax or Amberwax on a wooden rod | Terraria's first wings; Icarus |
| Duskmoth Wings (`exile_core:duskmoth_wings`) | 3 | In the dark, a climb costs half the stamina | 5.6 | 32 | Phantom membranes bound with Magebloom Fiber on a wooden rod | Hollow Knight's Mothwing Cloak |
| Samara Wings (`exile_core:samara_wings`) | 3 | No fall harms you, wings spread or not | 5.6 | 32 | Leaves tied to a Livingwood Twig with cordage | Terraria's Leaf Wings; the Deku Leaf |
| Cavebat Wings (`exile_core:cavebat_wings`) | 4 | Sneak in the air to hang in place | 6 | 30 | Leather on bone fingers, with a steel pin | Terraria's hovering wings |
| Cinder Wings (`exile_core:cinder_wings`) | 5 | Each beat sheds sparks: foes up to 5 blocks under you catch fire | 6.4 | 28 | Blaze rods and feathers around magma cream, on cobalt | Terraria's Flame Wings; Hades' Daedalus boons |
| Petrel Wings (`exile_core:petrel_wings`) | 6 | In rain or storm, a climb costs no stamina | 6.8 | 26 | Feathers, prismarine and a nautilus shell on a Dreamwood Twig with Pixie Dust (5×5 engineering bench or mechanical crafters) | Terraria's Fishron Wings |
| Dragonfly Wings (`exile_core:dragonfly_wings`) | 7 | A climb drives you the way you look, not straight up | 7.6 | 24 | Amethyst panes on a nickel harness | Terraria's dash wings; Celeste's dash |
| Aurora Wings (`exile_core:aurora_wings`) | 9 | A glide rests you: stamina comes back on the wing | 8.4 | 20 | A wing membrane and echo shard below platinum spars, with amethyst tips and Stardust (6×6 grand assembly table or mechanical crafters) | Terraria's endgame wings |

### Jetpacks

| Piece | Act | Its verb | Thrust, blocks a second | One piece of fuel gives | Made of | After |
|---|---|---|---|---|---|---|
| Kettle Pack (`exile_core:kettle_pack`) | 3 | Hold jump in the air to rise on steam. It burns the first coal, charcoal or Bio-Pellet in your bag | 7.2 | 8 s | A copper boiler round a bucket, on leather, with bronze jets | Terraria's Jetpack; Create's backtank |
| Powder Harness (`exile_core:powder_harness`) | 5 | Jump in the air for one blast upward. Each blast takes one gunpowder from your bag | 25 (one blast) | 1 blast | A Cinderslime Ingot between Dry Leather straps, with two steel tubes over gunpowder | Terraria's Rocket Boots; Team Fortress 2's rocket jump |
| Arc Pack (`exile_core:arc_pack`) | 7 | Hold jump in the air to fly the way you look. It draws on the charge cells you carry | 12.4 | 3 s | A charge cell and a redstone block cased in nickel | Tribes' and Titanfall's jump kits |

### Grappling hooks

| Piece | Act | Its verb | Reach at Agility 50 | Draws at, blocks a second | Made of | After |
|---|---|---|---|---|---|---|
| Hemp Grapnel (`exile_core:hemp_grapnel`) | 1 | It draws you to where it holds and hangs you there. Jump lets go | 12 | 11 | A Tide Fishing Hook between two iron prongs, tied to plant cordage | Terraria's Grappling Hook; Zelda's Hookshot |
| Silk Line (`exile_core:silk_line`) | 3 | The line keeps its length: you swing on it. Jump lets go with your speed | 16 |  | An iron hook and a spool wound with six lengths of cordage (4×4 workbench or mechanical crafters) | Worms' Ninja Rope; Spider-Man |
| Barbed Grapnel (`exile_core:barbed_grapnel`) | 4 | It bites creatures too: small ones are drawn to you, and you to large ones | 16 | 14 | A steel head with flint barbs, on string | Zelda's Hookshot; Just Cause's grapple |
| Sinew Sling (`exile_core:sinew_sling`) | 5 | It flings you toward where it holds and lets go as you pass | 18 | 30 | A Queen's Slime hook on a band of leather and slime | Terraria's Slime Hook; Titanfall's grapple |
| Reel Winch (`exile_core:reel_winch`) | 6 | A winch: jump winds in, sneak pays out, and you hang where you stop. Use lets go | 24 | 6 | An iron hook above a brass drum with Steel Cable at the centre and chain at both ends (5×5 engineering bench or mechanical crafters) | Deep Rock Galactic's zipline and grapple; Sekiro |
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
| Sprites | `tools/textures/item_drafts/gadgets_01_*` | the sheet's prompt, draft and ramps (`sheets.json`); fitted by `item_drafts.py` on 2026-12-19 from PixelLab candidates, since ChatGPT's quota was spent. The wings' worn skins are `tools/accessories/wing_skins.py`, drawn on the wearer by `gadget/client/WornGadgets` (#3597) |

A new piece is a row in its rules file with a new `Verb`, the verb's case in `step` or in `Aloft`/`Lines`, a row in
`gadgets.py` and a cell on a sprite sheet.

### What this changes, and what it leaves

| Thing | Call | Why |
|---|---|---|
| Tinkers wings (wing membrane, Act 8) | kept | They are the elytra: speed gliding and rockets. These wings climb and float, as Terraria's do. Aurora Wings are made from a membrane |
| Create Jetpack's hover pack (Act 4) | kept | Hovering in place to build is its verb; none of the three packs hovers |
| ParCool's grappling hook (Agility 60) and Critters and Companions' hook | **cut** (Ian, 2026-12-18: "build everything"; [#3598](https://github.com/cybersicilian/exilecraft/issues/3598)) | Rule 1 says one mod per job. Both recipes are off and both are cut in the ledger, replaced by the Hemp Grapnel; ParCool's ziplines and other moves stay. `GrappleReachMixin`, which scaled the Critters hook, is gone: the family reads `AgilityRules.grappleReach` itself |
| Sail-Wings, the Iron Harrier's keepsake | needs a new verb (#3594, #3600) | "Climb when you flap, each beat costs stamina" is now what every pair does |
| "Powered gear cut" (audit, 2026-11-28) | overruled for packs | Ian's word above. The Arc Pack runs on charge cells, the ammunition the pack's guns already carry |

## Sixteen more, from other games

Built (Ian, 2026-12-18: "build everything"; [#3599](https://github.com/cybersicilian/exilecraft/issues/3599)). Each is
one verb the pack had no accessory for, leaning on a system we already have. They are worn in the accessory pool
(`#exile_core:trinket/pieces`), and what does each verb is a worn-item tag (`#exile_core:trinket/<verb>`), so another
item can share one. The numbers are pure rules (`libs/exile-rules/.../gadget/Trinkets.java`), the verbs are Exile
Core's `trinket/` package, and the words and recipes come from `tools/accessories/trinkets.py`.

<!-- trinkets:begin -->
| Piece | Act | Its verb | Made of | After | Leans on |
|---|---|---|---|---|---|
| Hearth Pebble (`exile_core:hearth_pebble`) | 1 | It holds what it sat by: worn near a fire it warms you for 5 minutes after, worn in snow it cools you | Cobblestone packed around a Seared Brick | Don't Starve's Thermal Stone | body temperature |
| Pitcher's Mitt (`exile_core:pitchers_mitt`) | 1 | What you throw leaves your hand a quarter faster: flatter, and half again as far | Four pieces of leather laced with cordage and rubbed with Pine Resin or Tree Resin | Spelunky's Pitcher's Mitt | Throwing |
| Hobnail Stompers (`exile_core:hobnail_stompers`) | 2 | Land on a creature and it takes your fall. You bounce off unharmed | Leather soles with electrum springs above iron studs | Mario; Spelunky's Spike Shoes | fall damage |
| Dancer's Charm (`exile_core:dancers_charm`) | 2 | The emptier your bag, the faster you swing: up to a quarter faster with nothing in it | A feather and a copper plate on silver wire | Elden Ring's Blue Dancer Charm | the bag |
| Tracker's Nosegay (`exile_core:trackers_nosegay`) | 2 | Creatures near you leave a trail only you can see: green for beasts, red for foes | A night-picked Starheath Flower tied between two small flowers | Majora's Mask of Scents | hunting |
| Fallclimber's Fins (`exile_core:fallclimbers_fins`) | 3 | Hold jump in falling water to swim up it | Dried kelp and leather fitted with a Fin or Water Essence | Breath of the Wild's Zora Armor | waterfalls, streams, the Welkin's falls |
| Flank Bracer (`exile_core:flank_bracer`) | 3 | Blows from the front harm a quarter less. Blows from behind harm a quarter more | Two bronze ingots on a Dry Leather strap | Hades' Myrmidon Bracer | none |
| Mender's Cap (`exile_core:menders_cap`) | 3 | Stand still for 2 seconds and you, your party and your animals within 4 blocks mend half a heart a second | Mushrooms seeded with Infestation Spores on a wool cap | Risk of Rain 2's Bustling Fungus | the body, parties |
| Listener's Earring (`exile_core:listeners_earring`) | 3 | Speech and writing in a tongue you know less than half of read half clear | Gold wire above an amethyst, with Resonium Dust beneath | Majora's Mask of Truth | tongues |
| Coil-Spring Greaves (`exile_core:coil_spring_greaves`) | 4 | Hold sneak on the ground to coil, let go to leap: up to 6 blocks after a second and a half. The leap's own fall doesn't harm you | Steel shins on steel springs, strapped with leather | Castlevania's Gravity Boots | stamina |
| Spinneret Belt (`exile_core:spinneret_belt`) | 4 | Sneak while falling to spin a web floor under you. It frays after 20 seconds | Cordage and a spider eye above two spools and a steel spring on a leather belt | Deep Rock Galactic's Platform Gun | stamina |
| Blast Boots (`exile_core:blast_boots`) | 5 | Blasts you set off throw you but don't harm you | Leather boots lined with cobalt plates and proofed with gunpowder | Team Fortress 2's Gunboats | explosives, the Powder Harness |
| Aegis Phylactery (`exile_core:aegis_phylactery`) | 5 | A blow takes your mana before your health: 3 mana for each point of harm | Amethyst in a cobalt case, over lapis | Path of Exile's Mind over Matter | the mana bar |
| Bloodletter's Cuff (`exile_core:bloodletters_cuff`) | 5 | When your mana is nearly gone, the cuff takes a heart and gives a quarter of the bar back | A steel plate cuff set with Congealed Blood from the Ara Vitae | Path of Exile's Blood Magic | the mana bar |
| Stride-Air Soles (`exile_core:stride_air_soles`) | 6 | Walk off a ledge and you keep walking on air for a second and a half. Jump or sneak to drop | A Rune of Air between two Cloudcloth soles with leather straps, feathers and Elementium heels (5×5 engineering bench or mechanical crafters) | Ocarina of Time's Hover Boots | none |
| Mourner's Mask (`exile_core:mourners_mask`) | 6 | A foe you kill rises to fight beside you for 20 seconds. One at a time; champions and bosses stay dead | A bone mask tied with cordage, with Soul Dust above soul sand (5×5 engineering bench or mechanical crafters) | Risk of Rain 2's Happiest Mask | Summoning |
<!-- trinkets:end -->

The seventeenth proposal, the worn flask, was already built: a flask in the pool drinks one of its own charges when
health or mana runs low (`alchemy/WornFlask`, #1176).

How each is done, where it isn't plain from its line:

- **Coil-Spring Greaves** leap on the server: the wearer's client counts the sneak and asks, the server takes the
  stamina (10 to 25) and gives the push. The **Fallclimber's Fins** and **Stride-Air Soles** only steer the wearer's
  own client, and neither lifts them above where they stood.
- **Spinneret Belt** places `exile_core:spun_web`, a thin sheet with no item and no drops, three blocks square, for 25
  stamina; it rests two seconds between webs and does nothing while wings are spread.
- **Mourner's Mask** raises a fresh body of the same kind with the dead one's arms. It can't turn on a player, drops
  nothing, and is gone if the world loads it back from disk. Nothing in `#c:bosses` or
  `#exile_core:trinket/never_rises` (creepers among them) rises, nor anything with more than 60 health.
- **Aegis Phylactery** and **Bloodletter's Cuff** go through `Spellcraft.body()`, the pack's one mana bar; without
  Iron's Spells there is no bar and they do nothing.
- **Tracker's Nosegay** keeps each creature's last eight places within 24 blocks and shows them to the wearer alone.
  The pack had no tracks before it, so the trail is the nose's own.
- **Dancer's Charm** counts bare slots in the 36-slot bag: the pack weighs blocks you carry, not the bag.
- **Listener's Earring** is read where speech and pages are heard (`tongue/Hearing.withHelp`); it teaches nothing.

## Open

- [#3597](https://github.com/cybersicilian/exilecraft/issues/3597): wings and packs drawn on the wearer's back (they
  show only as their icon today), and a rope with body in place of the line.
- [#3600](https://github.com/cybersicilian/exilecraft/issues/3600): combinations, loot and research for the
  seventeen and for the sixteen (all are crafted only; `gen_research.py` has not been re-run for them).
