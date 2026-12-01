# Design calls: three Create addons Ian linked (30 Nov 2026)

Kept apart from [DESIGN-CALLS.md](DESIGN-CALLS.md), which is over its 60 KB budget. Ian pasted three Modrinth links
with no note, so each got a default by the content rules (docs/progression/README.md § "Rules every family
follows"). Each can be reversed by the line that names it. In-world checks are on the consolidated boot, #632.

## 1. Create Aeronautics: Curios Compat: cut (reversed by Ian, 30 Nov 2026)

- **Cut.** Ian, on the slot in every player's accessories panel: "I don't know what the fuck is the point of the
  typewriter". One permanent slot for one ship gadget isn't worth it. The jar, its `linked_typewriter` slot, its
  Y key and the player-slot overrides are gone. The Linked Typewriter itself stays as Simulated's placed block (sit
  at it to drive the ship). What follows is the call as first made.


- **Verb:** wear the Linked Typewriter and drive a ship's links from anywhere. Press Y ("Use Remote") and the
  typewriter you wear acts as if you had used the placed block. It plugs into what is already here: Simulated's Linked
  Typewriter (Act 4, Engineering 22, `ledger/vehicles.csv`) and Create's redstone links. MIT, 1.0.2, no items.
- **Its own slot, not the pool.** The compat finds the typewriter only in its `linked_typewriter` Curios slot, by
  name (`CuriosUtils.getEquippedLinkedTypewriter`). In the one accessory pool it would sit there and do nothing. Iron's
  spellbook set the rule for this case: a slot a mod reads by name stays the player's own. `linked_typewriter` is
  added to `AccessoryPool.OWN_SLOTS` and `gen_slots.py`'s copy, so the player keeps one typewriter slot and the
  typewriter isn't pool-eligible (docs/accessories.md).
- **Key:** Y, the mod's default, in-game context. Nothing else is on plain Y; Ctrl+Y stays Chisels & Bits' redo.
  `keybinds.py` passes with no clashes. No context rule: the key engine's `wearing` sees armour slots only, and a
  free key needs no rule.
- **Check at #632:** the slot shows with its icon, the typewriter goes in it and not in the pool, Y works while the
  ship is out of reach, and Ctrl+Y in a Chisels & Bits screen does not also fire it.

## 2. Create: All the Soup as You Go: merge into Delightful Creators, jar not added

- **Overlap.** Delightful Creators (kept, wave 1129d call 5) already registers a fluid for all three vanilla soups and
  every Farmer's Delight soup and stew, makes them in the mixer and bowls them with the spout. All the Soup would add
  a second fluid and bucket for each one: one job done twice (rule 1). It is also All Rights Reserved.
- **What was new is now ours.** Delightful Creators can't drain a bowl back into a tank. That one verb is fourteen
  rows in Exile Core's beverage table, `exile/beverages/soups.json`. `tools/beverages/gen_beverages.py` writes a
  `create:emptying` recipe per soup (bowl of soup to bowl plus Delightful Creators' fluid, at the amount its own spout
  fills, 333 or 250 mB) and skips the fillings that Delightful Creators already ships. Tomato sauce already had a
  drain. A soup has no keg recipe (new `"keg": false` row option): a keg brews, and a tank holds stew.
- **Not kept:** its suspicious-stew fluid that keeps effects. Suspicious stew stays a bowl.
- **Found on the way:** draining resets spoilage (#1051, true of drink drains already). Melon juice has two fluids
  (#1053).

## 3. Create: Infinite Railways: out for now (Ian's call, #1054)

- It needs Railways Untold, which the pack keeps out (ROSTER "Not added on purpose": server freezes and broken
  Dynamic Trees), and DESIGN-CALLS rails call 3 turned off that mod's generation: track out of the Wake Hall's
  512-block exclusion and a free Act 0 train.
- What it adds over Railways Untold (seed-planned main and branch lines, viaducts, sea bridges, catenary, designed
  for Tectonic) is the closest thing yet to call 3's "derelict lines of the old order". It still starts at spawn,
  links vanilla villages rather than Commons settlements, reshapes terrain along its lines and needs a new world.
  Whether to trial it is Ian's choice: #1054 has the options.
