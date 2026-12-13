# Town NPCs fleshed out: tongues, voices, requests, trades, shops

**High priority** (Ian, 2026-12-04): "Let's make sure town NPCs have dynamic, diverse, and occasionally foreign and
difficult (depending on locale) to understand linguistics (different languages), quests, trades, shops, etc. - let's
really flesh these systems out." Epic: [#2282](https://github.com/cybersicilian/exilecraft/issues/2282).

This push builds on systems that exist; it does not start new ones beside them.

| Piece | Exists | What this push adds | Issue |
|---|---|---|---|
| Tongues | `docs/languages.md`: tongues as word substitutions, Linguistics, hearing and study; all townsfolk speak common | A home tongue per town from its locale, dialects of common by distance, foreign-born townsfolk, interpreters | [#2277](https://github.com/cybersicilian/exilecraft/issues/2277) |
| Voices | Lang-key lines by situation and dialogue tags (#2114, #2229); registers and idioms planned (#2180) | A voice per townsperson: temperament, register, idioms, code-switching; lines composed from slots | [#2278](https://github.com/cybersicilian/exilecraft/issues/2278) |
| Requests | `story` model and Director compiled, not in play (#1660); wants (#1899), shortages (#2124), seasonal asks (#2241) | Everyday errands from ordinary townsfolk, sourced from the sim, detail gated by understanding, a town notice board | [#2279](https://github.com/cybersicilian/exilecraft/issues/2279) |
| Trades | Shops sell in lots at town prices (`world/TownShop`); Bartering skill | Barter at the town's valuations, haggling by temperament, skill and tongue, trade customs by people | [#2280](https://github.com/cybersicilian/exilecraft/issues/2280) |
| Shops | Each worker sells their product; regional staples unwired (#1459); the Emporium | Rosters by place, imports with origin, moving stock, keepers with character and hours, back rooms | [#2281](https://github.com/cybersicilian/exilecraft/issues/2281) |

## Order

1. **Tongues by locale (#2277) first.** Voices, haggling, requests and shop patter all read which tongues a townsperson
   speaks and how far the player understands them; it is also the riskiest piece (globe regions to cultures to
   generated tongues).
2. **Voices (#2278)**, then **trades (#2280)** and **shops (#2281)** side by side (they share the keeper's temperament).
3. **Requests (#2279)** last: they land on #1660's play-side runtime and use #1899, #2124 and #2241.

## Rules this push keeps

- **Foreign, never unreadable for good.** Every tongue can be learned by listening (docs/languages.md); a player's own
  buttons, prices, names and places always read. Difficulty comes from locale (distance, isolation, sea crossings),
  so the pods' region is easy and the far edges are hard.
- **Generated, not listed.** Tongues, voices, customs and rosters come from the seed and Exile Core's Peoples, as names
  do (memory: names from many generators); hand-written content is templates and slots.
- **True to the sim.** A request, a shortage line or an import comes from the economy and the town's history, never
  invented for the player (docs/lore-generation.md: text only states ledger facts).
- **Lean verbs.** Haggling is a short exchange on the item card, not a minigame; a request board is a `WorldBoard`; no
  new currencies, no XP or emerald rewards.
- **Multiplayer.** A town's tongue and stock are shared; what each player understands is their own.

## Calls taken by default

- A town's home tongue is drawn from its region's culture; common remains the trade tongue everywhere, spoken less
  the farther the town is from the pods and main roads.
- Dialects are partial substitution of common by the home tongue (a mix rate by distance), not separate tongues.
- Fixed-price cultures exist; trying to haggle there costs goodwill.
- Requests pay from the giver's own purse and goods, so a poor town's errands pay poorly.
- Haggling is wired into the shop counter (2026-12-13, not compiled): right-click something a townsperson sells to
  ask for some percent off (Ctrl-scroll changes the ask); the answer shows on the offer's card and a deal holds for
  the visit (Core `shop/Haggling`, Commons `world/TownHaggle`). A people's custom is that of the tongue a keeper was
  born to and stands once as a card (`exile/hints/trade_customs.json`); an offence and a fixed-price people's memory
  are saved per trader (`town/HaggleMemory`). Two townsfolk swap goods in view at the market hour
  (`world/FolkSwaps`). `TownHaggleGameTest` covers scarce goods buying more, tongue and Bartering, and fixed price.
  The rules (`libs/exile-rules` `folk/Haggle`): five tempers drawn per person (stingy 4%, fair 10%, soft 16%, gullible 24%, proud 10% and quick to take
  offence), six customs by a people's seed (open, gift first, fixed price, tea first, barter only, credit to kin), and
  a trader's give in four equal shares: their mood, their goodwill, the buyer's Bartering, and the tongue (whole only
  in the trader's own). One counter, then refusal; a push past what the temper bears costs 10 goodwill for 3 days.

- Shops by place are built (2026-12-13, #2281, not compiled): a town's roster of shops by size, land, people and
  links (`economy/trade/ShopRoster`, `world/TownShops`; `/commons shops` reads it out), imports dearer the farther
  with their origin on the stack, odd lots that change every two days, a keeper's word on what they are out of,
  shop hours by the town's sun, the sign in the town's script. Defaults in DESIGN-CALLS.

## Questions for Ian (not blocking)

- Should some remote towns speak **no** common at all (only an interpreter or study gets you in), or does every town
  keep at least one common speaker?
- Are named places' locals allowed to refuse service to a player who speaks only common (a soft gate), or only to
  charge more?
