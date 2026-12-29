# Holders

Ian, 2026-12-07. First, seed packets: seeds of one kind "auto-consolidate into a 'seed packet' which acts as a storage
just for that type of seed", "conscientious of preserving genetics and other properties". Then, asked which other
systems of that kind to build diegetically: "I like all of these suggestions". A holder is a container for one kind
of thing. It forms by itself, keeps every item exactly as it was, and shows what it holds. All holders share one core
in Exile Core. Each holder is a data file plus a sprite.

## Refilling a hand

After the last loose seed, Stack Refill looks in open rows for the same line with the same name and properties.
It can also use the other hotbar slots when enabled. It leaves seeds in packets and on fence posts alone.
A spare tool can have different wear. Mouse Tweaks skips closed rows and inactive crafting cells.

## The holders

| Holder | Item | Holds one... | Kind key | Use | Holds |
| --- | --- | --- | --- | --- | --- |
| Seed packet | `exile_genomics:seed_packet` | seed or sapling (`#exile_genomics:packetable`) | item | plants the selected line | 4 stacks |
| Bee box | `exile_genomics:bee_box` | bee species (princess, drone, queen) | `bee_species` | none; the loupe reads the selected bee | 64 |
| Creel | `exile_core:creel` | fish species (`#minecraft:fishes`) | item | eats the selected fish | 64 |
| Brew bandolier | `exile_core:brew_bandolier` | brew family: flask, draught or coating, by base and effects | `brew` | drinks, throws or coats, through the brew's own checks | 8 |
| Critter jar | `exile_core:critter_jar` | critter: netted, by creature; bottled butterflies, by species | `critter` | releases the selected critter | 12 |
| Specimen tray | `exile_core:specimen_tray` | gem (by gem id) or mineral specimen | `specimen` | sets a specimen out on display | 24 |
| Letter bundle | `exile_core:letter_bundle` | sender's letters (written books by author) | `book_author` | opens the selected letter | 32 |

There is **no map case**. Exile Wilderness's atlas (`exile_wilderness:atlas`) already gathers loose maps and opens
them, so a map case would be a second item for the same job (rule 1). The Tide fish satchel stays cut; the creel does
its job.

## How every holder works

- **It forms by itself.** When one kind a holder takes stands in two or more stacks in your own 36 slots or the
  worn pack's rows (`fold_at`), they fold into one holder, made in the first stack's slot. The check runs every half second on the
  server and never while something is on the cursor. One stack alone stays loose, since it already takes one slot.
  Later stacks join the holder. When a holder is full, the next stacks wait loose until there are two of them again.
  Nothing crafts a holder, and an emptied one is gone.
- **Picked-up things join it** (`pickup`, on for all but letters).
- **Every item stays whole.** A holder sorts its items into lines. A line is every item that is the same item with
  the same components: a seed's genome, a fish's length and food stamp, a brew's grades and charges, a critter's saved
  creature, a gem's purity, a letter's pages. An item taken out, or used, is exactly the item that went in.
- **Use.** Using the holder uses the selected item. The item itself does it: it sits in your hand for that moment,
  so every rule it has when loose still applies. A timed use such as drinking or eating starts only if the item's own
  use agrees, so a flask with no charges and a draught past your tolerance are still refused. The holder is then used
  for the item's time, and the item finishes it. Whatever the use leaves behind goes back into the holder if it is
  the same kind (a flask with one charge less), otherwise into your inventory (a bottle, the empty butterfly net).
  Written books are opened on the client, as a held book is.
- **Sneak-use in the air** steps to the next line. The name above the hotbar shows which one, e.g. "Packet of Wheat
  Seeds (2 of 5)".
- **In a screen** it works like a bundle: click something of its kind onto the holder (or the holder onto it) to put
  it in; right-click the holder with an empty hand to take a stack of the selected line out.
- **Reading it.** The holder draws its selected item at half size in its window and shows how many it holds where a
  stack shows its count. The tooltip lists the lines with their counts. With a Breeder's Loupe carried, seed lines say
  what their genes show, e.g. "Bountiful, Brisk", "Wild type", or "Unbred" for a seed never planted. The loupe also
  reads a holder in the other hand as its selected seed or bee.
- **On the belt.** The first three kinds of holder you carry hang at your waist, hotbar first: right hip, left hip,
  then the small of the back. They are drawn from the body after the species body has shaped it, and they sway as you
  walk. There's no slot. The server sends each player's belt (which holder items they carry, not what is in them) to
  everyone who can see them.
- **Blocks and creatures take the selected item (#2686).** Using a holder on a block that takes the item itself
  hands that block the selected item, as if it were loose: a seed packet on a composter composts one seed of its
  selected line. Sneaking skips the block, as vanilla does. A creature that refuses the holder is offered the
  selected item next, so a packet held out feeds and breeds chickens and tames parrots, and a creel tames cats.
- **Crafting draws from holders (#2686).** A holder lying in your inventory or in a chest is storage of its own to
  everything that crafts from nearby storage (stations and the recipe rack, the nearby panel, town stock): each line
  is a slot, and taking from it takes from that line (`HolderStore`, beside the parts pouch's view in
  `storage/pouch/Pouches.inside`). The Ledger's Plan counts a holder's lines as things you have. Your own hand grid
  stays a grid you lay by hand: take a stack out of the holder with a right-click, as from a bundle.
- **The worn pack folds too (#2686).** Your own 36 slots and the rows of the pack on your back fold as one
  inventory, your own slots first: seeds in the pack join the packet you carry, and two loose stacks in the pack fold
  into a packet there.
- **The critter jar shows its critters alive (#2714).** In the hand, in a slot and on the belt the selected critter
  stands in the glass as its own creature, turning and bobbing, a butterfly's wings beating. Set on a shelf (anything
  that displays items fixed) or dropped, the jar is a small terrarium: a moss floor and up to four of its critters side
  by side. A netted critter is the creature saved when it was caught; a bottled butterfly is the butterfly of its
  species. Anything else in a jar shows as its item in the window.
- **Quick drink (#2930).** Y drinks a flask from the brew bandolier on your belt without letting go of what you
  hold: its selected line if that flask has a charge, else its first that does (a loose flask in the hotbar or off
  hand serves when no bandolier does). The drink is instant; the flask's drink time follows as a cooldown on every
  flask. The flask goes back on the belt a charge less. Code: `alchemy/QuickDrink`, `alchemy/client/QuickDrinkKey`.

## Pinned packets

Sneak-use a seed packet on the top of a fence post to pin it there. It then replants every ripe crop of its kind
within 4 blocks (one up or down) from its selected line, and pays one seed each time.

- **A replanting harvester** (RightClickHarvest, Create): the crop left standing takes the pinned line's genes, and
  the seed the harvester took back drops beside it.
- **A broken crop:** the pinned line's seed is planted in the empty farmland.
- **Taking it back:** right-click the pin with an empty hand; breaking the pin drops the packet.
- **Seed Vault** (Farming 65, `farming.seed_vault`; Ian's re-aim, #3036): a packet pinned by a farmer with the perk is
  vaulted. It replants from its line and pays no seed, so the pinned line never runs out.
- **A hired farmhand** (Exile Command's field work, #2713): the pin pays the seed of its line for the cell it
  harvested and the farmhand plants it; every drop goes to the field's out crate. Command reaches it through Core's
  `CropTraits.pinnedSeed` and `planted` (Genomics installs them), so seed sown from the field's stock keeps its genes
  too. Taking the seed settles the cell, so the pin doesn't replant it a second time.

## Seed library

A cabinet of drawers for seeds and saplings of every kind, past what a packet holds (#2684, `exile_genomics:seed_library`,
Act 0: three wooden slabs over four planks and two paper at the crafting stump).

- **Putting in.** Use it with a seed packet (every line goes in) or with anything a packet takes. Sneak-use it with an
  empty hand to empty every packet and loose seed in your own 36 slots into it. Hoppers, funnels and pipes feed it
  loose seeds, and packets only whole; nothing is pulled out of it that way.
- **Lines stay whole.** It keeps lines as a packet does (`HolderLines.Line`: same item, same components), lines of one
  kind side by side: 128 lines of up to 1024 each.
- **The board.** Use it with an empty hand (or holding anything it doesn't take) and its lines stand up on a world
  board over it: a card per line, its count, the plate's search. With a Breeder's Loupe carried, the name written on the
  board carries the line's genes ("Wheat Seeds · Bountiful, Brisk"), so the search finds a line by a gene.
- **Taking out.** Use a card for a seed packet of that line (as much as a packet holds); sneak-use it for one loose stack.
- **Broken,** it drops everything packed in seed packets.
- Code: `mods/exile-genomics/.../library/` (`SeedLibrary` registration and server rules, `SeedLibraryBlock`,
  `SeedLibraryEntity`, `LibraryPayloads`, `client/SeedShelf`; `SeedLibraryGameTest`).
- **Ledger:** Fields' *A seed packet* and *The seed library*, Fishing's *The creel*, Critters' *A jar of critters*
  (2026-12-11), beside Alchemy's bandolier and Gemcutting's specimen tray.

## Where it lives

- **Core**, `mods/exile-core/src/main/java/com/cybersicilian/exile_core/holder/`:
  - `HolderLines`: the contents data component `exile_core:holder` (kind, lines, selected, capacity).
  - `HolderType`: the datapack registry `exile_core:holder` (`data/<ns>/exile_core/holder/<item>.json`), with
    `takes`, `key`, `capacity` or `capacity_stacks`, `fold_at`, `pickup`, `use`.
  - `KindKeys`: what counts as one kind. Built in: `item`, `potion`, `brew`, `critter`, `specimen`, `book_author`,
    `component:<id>`. Other mods register their own: Genomics registers `bee_species`.
  - `HolderItem`: the one item class every holder is.
  - `Holders`: registration, folding, pickup, and Core's holders.
  - `BeltSync`: the belt payload.
  - `HolderStore`: a holder in a container slot as storage, for crafting from nearby storage.
  - `client/HolderClient`: the decorator and the letter reader.
  - `client/HolderBelt`: the waist layer.
  - `client/CritterJarRenderer`: the critter jar's live critters and its terrarium look.
  - `HolderGameTest`.
- **Genomics:**
  - the seed packet and bee box items (`ExileGenomics`);
  - `SeedLines`: the loupe's line notes;
  - `BeeGenes.species`: the bee box's key;
  - `BeeGenes.discover`: a boxed bee carried is discovered in Complicated Bees' breeding tracker, through
    `HolderItem.CARRIED` (#2715);
  - `PinnedPackets`: the block, block entity and replant rule;
  - `client/PinRenderer`;
  - `gametest/SeedPacketGameTest`.
- **Tags:** `#exile_core:holder/<name>` for Core's holders; `#exile_genomics:packetable` and `#exile_genomics:bee_box`.
- **A new holder:** register a `HolderItem` in any mod, add its data file, its tag, a lang name and a `.of` name
  ("Creel of %s"), and its sprite. If no built-in key fits, register a key with `KindKeys.register`. Its lines'
  items are not ticked; a mod that needs to hear what a carried holder holds adds to `HolderItem.CARRIED`.

## Limits and what's next

- Sprites are vanilla stand-ins (#2685).
- Nothing is compiled or booted yet; the check is #2712.
- The seed library (above) is uncompiled; its sprite is a drawn stand-in. Compile, test and play: #3332.
- System status: [systems/storage.md](systems/storage.md).
