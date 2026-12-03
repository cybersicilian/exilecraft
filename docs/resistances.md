# Resistances

Ian, 2 Dec 2026: "Clothing (and armor) should have various elemental / environmental resistances, shown in their
tooltips (thinking like from DCSS)".

Worn things carry **pips** of a resistance: `+` to `+++`, or `−` to `−−−` where a piece is weak to it. The pips on
everything worn add up and are held to three either way; a spare pip can cancel a weakness. `Resists` (libs/exile-rules)
holds the rules and `ResistsTest` checks them.

| Pips | −−− | −− | − | none | + | ++ | +++ |
|---|---|---|---|---|---|---|---|
| Harm that lands | 2 | 1¾ | 1½ | 1 | ½ | ⅓ | ⅕ |

| Resistance | Damage (tag `exile_core:resists/<id>`) | Also |
|---|---|---|
| Fire | fire, lava, molten metal, fire spells | |
| Cold | freezing, ice and frost spells | a blizzard's frost builds to less |
| Lightning | lightning, shocks, live wires | |
| Poison | poison, venom, nature spells | |
| Acid | acid | |
| Decay | withering, blood and soul harm | |
| Arcane | other spells, potions of harming | Resonance sickness |
| Foul air | sandstorm grit, choking | lung sickness (smoke, dust, ash) |
| Radiation | radiation | radiation sickness |
| Pressure | barotrauma | pressure sickness (the Deep) |

A sickness's dose is cut after a shield's (`protected_by`, lead lining), so the two multiply. A resistance is only listed
if the pack has the danger; thin air, hunger and falling have none.

A player's **affinity** for a harm ([skills-niche-9.md](progression/skills-niche-9.md)) multiplies with the pips:
`Resistances.lands` takes both, so every harm and dose above meets them alike.

## What counts

- **Armour** from its armour slot. Armour in a vanity place is a look and gives nothing.
- **Clothes and cloaks** from their vanity place: the one thing worn there that gives anything. It replaces the older rule
  that they were looks only.
- Mobs and townsfolk in armour resist too.

## Where the pips come from

- **Items:** the synced data map `data/exile_core/data_maps/item/resistances.json` (`exile_core:resistances`). Every one of
  the clothes and the cloak has an entry; a new garment in `exile_core/clothes.json` needs one.
- **Tinkers armour:** each material a piece is made of (plating, maille, cuirass; one used twice counts once), in
  `data/exile_tinkers/exile_tinkers/material_resists/pack.json`, as a whole set's pips. Each piece carries one pip of it:
  the chest first, then legs, head, feet (`Resists.piece`), so a set of one material gives exactly that material's pips.
- Another mod adds a reader with `Resistances.add`, or an item with an entry of its own in the data map.

The card shows an icon and its pips for each (`resist/client/ResistTooltip`); Alt gives the words, and each opens what it
does. The numbers are a first pass: no balancing has been done.

## Not done

Not seen in a client yet ([#1800](https://github.com/cybersicilian/exilecraft/issues/1800)).
