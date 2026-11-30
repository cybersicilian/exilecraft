---
name: design-rulings
description: Ian's specific design rulings for the pack (Act 0 by hand, blocks keep state, one handle, ghost slots, roped stockpiles, storage premium, fuel as energy, no coin making)
metadata:
  type: feedback
---

Split out of [[design-principles]] (29 Nov 2026) to keep each file under 4KB.

- **Act 0 is by hand (Ian, 29 Nov 2026, #156, merged PR #174).** Vintage Story-style mechanics, our content: knapping on the ground into Tinkers heads, clay forming, pit kiln, charcoal pit, crucible + one-use moulds for the first copper heads, bow drill lights campfires (placed unlit), rain douses open fires. Tinkers' part builder is Act 1. Inventory grid is 1x1; the crafting stump (crafts on the block) is the first station. Follow-ups #164-#170.

- **Blocks keep their state (Ian, 29 Nov 2026, universal).** Any of our blocks that holds state or upgrades drops itself when broken, even in creative, and keeps that state on the item (placing restores it). Inventory contents still spill. One shared mechanism in Exile Core (`KeepsState`) plus an audit check; in-world worksites (pit kiln, charcoal pit, knapping surface, clay forming) are exempt.
- **One handle (Ian, 29 Nov 2026).** Tough Handle and Tool Handle are the same part; tools that need more use "takes 2 handles", never a separate part. No redundant parts generally.
- **Restricted slots show ghost icons (Ian, 29 Nov 2026).** Any slot in our screens that accepts only certain items draws a faint icon of what goes there.
- **Stockpiles are roped posts (Ian, 29 Nov 2026).** No stockpile item and no auto-pairing: plant 4 sticks as posts and rope the corners with cordage into a quadrilateral; cordage cost scales with rope length; size limited by cordage and Construction, not a fixed cap. Posts sit outside the interior. Rope cordon, tally on a corner post, right-click view, height resizes live with block updates.
- **Storage is a premium (Ian, 29 Nov 2026).** Early containers are small and each has a niche verb, not raw size: basket 3 slots (cheap), hide sack 4 (carried with contents), crate 6 (3 planks + cordage, a solid block), crock 4 / storage jar 6 (food keeps). Stockpiles start 3x3x2 and grow with Construction. Bigger storage is gated later in the progression.
- **Fuel is energy, not recipes (Ian, 29 Nov 2026, universal).** Fuelled blocks (pit kiln, campfire, charcoal pit, crucible fire...) count any burnable by its burn value against an energy threshold; kindling only ignites. Campfires burn down, go out unless refuelled, rain douses them, fuel level shown visually. Hand tools like loose stones and the bow drill have durability; skeuomorphic actions (bow drill, knapping, clay shaping, stump crafting, kiln filling) get animations.
- **Coins can't be made (Ian, 29 Nov 2026).** No recipe, press, cast, mint or trade turns materials into coins, and nothing melts them back. Coins enter only from loot, mob drops, townsfolk trade and bounties. Commons' ingot->coin recipes deleted; Deco pressing, Tinkers coin casts/melting and Create Metallurgy coin melting off. Rule in docs/progression/README.md.
