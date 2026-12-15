# Stores and fences

Stolen goods, the fence, the locksmith, and finding things in a shop. Part of the crime work
([README.md](README.md), docs/realms.md § R10). Code: Exile Commons `law/fence/`, `world/TownShop`,
`world/MarketStallBlock`; Exile Core `shop/` and `shop/client/`; rules `crime/FenceRules` (pure, JUnit).

## Player flows

1. **Find a store.** A townsperson who keeps shop wears the shop mark over their head (`TownMarks`, from
   `TownShop.keeps`). A fence wears it only for players who carry marked goods (`FenceVerb.mark`), so the fence
   shows itself to those who need it and to nobody else.
2. **Open it.** Use them: the talk box opens (`TownTalk`). **Shop** opens the shop window (`TownShop.serve`, Core
   `ShopScreen`). A specialist's one verb is the other button (the fence's **Sell marked goods**).
3. **Search.** The window's search line sits over the goods (#1752, `ShopSearch` on the Ledger's `ListSearch`).
   Ctrl/Cmd+F goes to it, Escape empties it. Two filter chips: **what you can trade now** (you can pay, or have the
   goods it wants) and **what this shop buys**. The window keeps its size while you type.
4. **Buy.** Click a good (one trade), Shift-click (as many as you can). Coins come from the purse first (`Shop`).
5. **Sell.** Set goods on the counter (the nine slots under the grid). Each shows what it fetches; **Sell** takes
   them all (`CounterTrade`, `ShopValues`). Ctrl-click a good in your inventory sells it at once.
6. **A refusal.** Goods that bear an owner's mark (`LiftedMark`, set by pickpocketing and theft) show a red hand on
   the counter, and their tooltip says why: honest shops won't buy them; a fence will. Ctrl-clicking one gets the
   merchant's "no". The first refusal writes one Diary note: "a fence buys these" (`exile_core:stolen_refused`,
   `hints/stores.json`). A market stall refuses too: the merchant says so and the counter knocks.
7. **Find a fence.** A fence moves into a town or city once three crimes have reached its law (arrival kind
   `underworld`, `Fences`, `FenceData`); the Census Board shows the count while one is waiting. Ask around: a friend
   names the town's fence (`Fences.fenceIn`, used by the talk lane's `Trades`).
8. **Use the fence.** **Sell marked goods** opens the fence's window: the same shop window, where the counter takes
   only marked goods and quotes the fence's price (`FenceSale`). With nothing marked on you, the fence says so
   instead. At Fencing 45, holding marked goods turns the button into **Wash the mark** with its fee in coins: pay
   it and the mark comes off what you hold, so honest shops take it.
9. **Locks.** The locksmith sells lockpicks and the iron, brass and steel locks (steel after the Foundry Keeper).
   Fitting a lock needs no one: sneak-use it on a door, gate, trapdoor or container (Core `lockpick/`).

## Prices

- **Honest price:** what an honest shop here pays for the goods were they clean: the market's price
  (`ShopValues.appraise`). Goods no market buys are priced by rarity: 2, 10, 40 or 150 copper each
  (`FenceRules.unlisted`).
- **The fence pays** half the honest price (`FenceRules.CUT`). Regular (Fencing 20) halves the cut. Fencing's
  `fence_s_cut` takes up to 30% more off the cut; `price_marked_goods` adds up to 20%; Pickpocketing's
  `lifted_items_sell` adds up to 20%. Never more than the honest price, never less than a copper.
- **Wash fee:** a quarter of the honest price, at least 10 copper, by the price level and the fence's mood.
- **XP:** each sale trains Fencing (`exile_commons:fence_sale`, 3 + 2 per hundred copper paid, up to 8 hundreds);
  a wash trains it too (`exile_commons:fence_wash`, 5). Rows in Core `act_xp/stores.json`.
- **Mood (#1801):** a worker's shop prices follow their mood like a stall's (`Mood.priceFactor`: 1.2 miserable to
  0.8 happy), on top of the customer's markup (`TownShop.open`).

## Decisions

- **#1447, `lifted_items_sell`:** the owner's mark does not tell a lift from a burglary, and only a fence buys marked
  goods, so the bonus raises what a fence pays for any marked good. Clean Hands lifts carry no mark and sell
  honestly, without it.
- **The fence is the only buyer.** No honest offer, market buyer or stall takes marked goods (`ShopPrice.marked`,
  `ShopValues.refuses`); vanilla's auto-fill skips them too (`Shop.fill`). In its own window the fence buys nothing
  unmarked.
- **Verb, not shop.** The fence keeps no stock; its verb is the sale, so its talk box has one button. Wash takes that
  button while marked goods are in hand at Fencing 45: one press, no extra menu.
- **Locksmith: wares only.** A fitting service was dropped: fitting is already one sneak-use. No other new store:
  none had a verb no existing specialist has.
- **Arrival by crime.** A fence comes where crime reaches the law (three crimes, town or larger), counted from the
  law's own heat changes (`Law.listen`).

## Open work

Fencing's perks are in play (#2629; `law/LawPerks`, `law/talk/Underworld`): Know a Guy (whoever keeps the tavern
in a town with no fence puts the nearest fenced town on your compass card for a day), Far From Home (up to half again
on the marked-goods bonus at 2,000 blocks from the town the goods came from), No Questions (fences turn artifacts,
goods epic by nature, away from anyone without it), Back Room (the watch looks away while you stay near the fence, two
minutes at most) and Made (every fence keeps no cut). Tax Evasion's Cash Only takes the whole cut off too
(`LawPerks.cutOff`; Ian's call of 2026-12-14). Still to wire: Shopping List (70) and Front (99, a shop you own
works as a fence for your group), which wait on fence stock and Property. The Trading
Post (Exile Compat) still needs the stolen-goods refusal. Fence and locksmith need `exile_looks` entries.
