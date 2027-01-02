# Explosives: thrown charges

Ian, 2026-12-03: "I want a diversity of explosives like Terraria has". By three question cards he took every charge
proposed ([#1956](https://github.com/cybersicilian/exilecraft/issues/1956)). Exile Core holds them all
(`mods/exile-core/src/main/java/com/cybersicilian/exile_core/explosive/`); TNT stays vanilla's placed charge.

## The charges

Each is a verb (rule 2), made at the workbench, thrown with use, lit as it leaves the hand. Acts and skills are
the ledger's (`docs/progression/ledger/explosives.csv`); fuse, size and throw speed are data
(`data/exile_core/exile/explosives/charges.json`).

Fire Tinkers’ grout for seared shells. Press combs for Beeswax or take Amberwax from the Thrummother for Honey Bombs and Beenades. The Magma Bomb takes a
TFMG fireproof brick fired from fireclay. Paper casings can use parchment made from raw hide and slaked lime.

| Charge | Act | Made from | Does |
|---|---|---|---|
| Clay grenade | 1 | gunpowder, flint, seared brick (two) | hurts and knocks back what is near; breaks no blocks. The pack's one grenade: CGS's frag grenade and Superb Warfare's grenades are cut to it |
| Powder bomb | 1 | two gunpowder, seared brick, cordage | heaves soft rock, as hard as stone (hardness 2), and drops every block it breaks |
| Fill bomb | 1 | gunpowder, seared brick, four dirt | fills every open cell in a ball of 2.5 with dirt, except where a head is |
| Wet bomb | 1 | gunpowder, seared brick, water bottle | puts out fire and burning creatures, turns lava to obsidian (source) or cobblestone (flow), wets farmland, douses campfires and candles, hurts what water hurts |
| Smoke bomb | 1 | saltpeter, sugar, parchment or paper (two) | a cloud of 4 for 10 s that no sight passes: Stealth's noticing (`WorldSight`) and mobs' targets |
| Confetti popper | 1 | gunpowder, parchment or paper, two dyes (four) | a bang and a burst of colour. Harmless |
| Bomb fish | 1 | a rare Tide catch in overworld water | thrown, a powder bomb's blast. Not made |
| Bore charge | 2 | two gunpowder, two iron plates, clay (two) | cuts a tunnel two high and 12 long into the face it sticks to, or the way it flew; a shaft when it points up or down. Stops at liquid or anything harder than stone |
| Honey bomb | 2 | gunpowder, Beeswax or Amberwax, honey bottle | hostiles in 4 slowed for 6 s; everyone else heals for 5 s |
| Dry bomb | 2 | gunpowder, seared brick, two quicklime | its quicklime drinks every liquid in 4 and unwaterlogs blocks |
| Beenade | 2 | gunpowder, glass bottle, two pieces of Beeswax or Amberwax | four angry bees that go for the nearest hostiles in 12 and leave after 20 s |
| Dynamite | 3 | nitric acid, fat, clay, parchment or paper (two) | a big blast that breaks hard rock and ore up to deepslate (hardness 5); some blocks shatter to nothing |
| Magma bomb | 4 | gunpowder, fireproof brick, two magma cream | sets all within reach alight for 8 s and splashes lava on the ground that cools to stone in 10 s |

**Dynamite's chemistry** (rule: element names are real chemistry): nitric acid is the retort's aqua fortis,
saltpeter distilled with green vitriol over a fire (`exile_core:lab/aqua_fortis`, Chemistry, Act 2, iron oxide
left over); fat gives the glycerol, clay is the kieselguhr that makes nitroglycerin safe to carry.

**Bomb rabbit:** a powder bomb used on a grown rabbit straps it on, lit. The rabbit hops at the nearest hostile
and goes off beside it, or where it is after 15 s or when it dies. The blast is credited to whoever strapped it.

## Black powder by ratio

Black powder is mixed in the mortar and pestle ([#986](https://github.com/cybersicilian/exilecraft/issues/986);
`explosive/BlackPowder.java`). Sneak-use the mortar with saltpeter, sulphur or charcoal in the other hand and one goes
into its bowl (twenty parts at most; the tooltip lists what is in it). Use it with the other hand empty and the bowl is
ground to gunpowder, one for every two parts. The closer the mix is to 75/10/15 (saltpeter, sulphur, charcoal), the
higher the powder's grade (`exile_core:powder_grade`, 0 to 100): 15/2/3 is 100, 7/1/2 is 88, equal thirds are 0. With
no saltpeter or no charcoal the bowl will not burn and is lost. Grinding trains Chemistry (half an XP a part).

A charge made at the bench with graded powder keeps its grade, and its blast is 0.6 times as big at grade 0 and 1.2
times at 100 (on top of Siegecraft's strength; the beenade and the popper stay the same). Gunpowder with no grade (a
creeper's, a chest's) counts as 1.0, about grade 67. Bullets made at a crafting grid from graded powder keep its grade
(`#exile_core:graded_rounds`, Iron's Arms bullets). A reload gives the gun the grade of the loose bullets carried,
averaged by count (a box's count as plain), and each shot's damage scales by it, 0.6 to 1.2 times
(`compat/guns/IronsArmsAmmo`, on Iron's `ComposeShotEvent`). Chemistry's True Ratio perk (Pyrochemist) grinds powder ten
points better, up to 100.

## Casings

Every charge comes in three casings, carried on the stack as `exile_core:casing` (the name says "Sticky Dynamite";
the icon shows a corner mark):

- **Plain** rolls to a stop.
- **Sticky** (the charge and any binder, `#exile_core:binders`) sticks to the first block or creature it touches.
  On a block it holds till the block is gone; on a creature it rides it.
- **Bouncy** (the charge and rubber, `#exile_core:explosives/rubber`) bounces off walls and floors, losing a
  quarter each time.

A bore charge cuts into the face it sticks to, so sticky is the tunneller's casing.

## How it plugs in

- **Claims and protection:** blasts go through `level.explode`, so every explosion hook sees them (claims,
  worktops, the war damage record). What a charge places (dirt, lava, quenched rock) is a block place by its
  thrower, cancelled where they may not build.
- **Siegecraft:** a charge you threw or a rabbit you strapped going off is the `exile_core:charge` act (TNT's).
  The materials and workbench determine what you can make. Acts 2 through 4 carry Siegecraft practice ratings of 10, 15 and 22.
- **Throwing:** lit charges are in `#exile_core:projectiles/thrown`, so their hits train Throwing.
- **Sapper:** sells TNT, clay grenades and powder bombs, then dynamite after the Foundry Keeper (`sapper.json`).
- **Dispensers** throw any charge.

## Skills

Bomb Squad and Siegecraft act on lit charges (`explosive/Defusing.java`, [#1958](https://github.com/cybersicilian/exilecraft/issues/1958)):

- **Snuff** (anyone): use a lit charge with an empty hand (or a water bucket, which stays full) and it goes out and
  comes back to your hand, casing and all; that trains Bomb Squad (`exile_core:snuff`, 8 XP). Bomb Squad's gunpowder
  bonus is the chance of a gunpowder with it. An empty hand on a bomb rabbit takes its bomb off, and it is a plain
  rabbit again. A buried mine is picked up the same way.
- **Return to Sender** (Bomb Squad 99): an empty hand throws the lit charge back instead, its fuse still burning;
  sneak to snuff it.
- **Smother** (Bomb Squad perk): wool placed against a lit charge or primed TNT muffles it to a puff.
- **Chain Break** (Bomb Squad perk): snuffing one charge snuffs every lit charge within 3 blocks.
- **Charge strength** (Siegecraft bonus, +30% at 99): every charge you throw is that much bigger: blast power, the
  bore's length, a payload's reach. The beenade's bees and the popper's colour stay the same.
- **Fuse Lore** (Siegecraft perk): thrown sneaking, a charge has half its fuse.
- **Mines** (Siegecraft perk): sneak-use a charge on the top of a block and it is buried there, lit but waiting.
  When a hostile comes within 1.5 blocks it clicks and goes off half a second later.

Left for later: Fuse Sight (a closing ring on a lit fuse), Snip and Hot Potato (they act on TNT), Fuse Lore's wired
trigger, and Defuse, Breaching Charge and Undermine (they need raiders' charges and structure checks).

## Files

- `explosive/ChargeKind.java` (the thirteen, their defaults), `Casing.java`, `ChargeTable.java` (the data's
  numbers), `ChargeItem.java`, `ThrownCharge.java` (flight, bounce, stick, fuse), `Blasts.java` (what each does),
  `Lingering.java` (smoke clouds, cooling lava, beenade bees), `BombRabbit.java`, `Defusing.java` (the skills),
  `BlackPowder.java` (the mortar's mix and the powder grade),
  `Explosives.java` (registration); `ExplosivesGameTest.java` (#1957).
- `tools/explosives/gen.py` writes the recipes, item models, lang (`assets/exile_explosives/lang/en_us.json`),
  `charges.json`, the rubber tag and the bomb fish's Tide catch; `--check` says if any is stale.
- Sprites: `textures/item/explosive/`. The charges are ChatGPT drafts fitted to 16 px (the `charges` and
  `charges_02` sheets of `tools/textures/item_drafts/`, through `tools/textures/item_drafts.py`;
  [#1960](https://github.com/cybersicilian/exilecraft/issues/1960)); the prompt that passed the image tool's filter
  describes them as quarry and festival supplies, by look. The casing marks are drawn by rule in
  `tools/explosives/sprites.py`. Preview `docs/art/explosives-sprites.png`.
