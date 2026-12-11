# Talking with townsfolk

Ian, 2026-12-11, first "we also need vastly more dialogue options", then, seeing the result: "simplify NPC menus,
please. Don't just have dialogue for the sake of dialogue." So the rule for the talk box (Exile Core `cue/Talk`) is:
**a button does something or tells the player something they will use; anything else goes.** Information rides on
what is already there (the greeting, the shop, the town reply) instead of adding buttons.

## The row

| Button | Shown | Does |
| --- | --- | --- |
| Shop | keeps a shop | Opens their trade; with nothing to trade, they say why (below) |
| A specialist's verb, Commissions | specialists | Heal, Quest, Help; their commissions |
| Errand, Rent, This room could be yours | when one stands | Takes the errand, rents the room, offers a free bedroom |
| Happiness | everyone | Their mood, what it does to prices, the neighbours they like and don't, their room, the land |
| Dialogue-tag asks, lesson, hire, Scribe, law, watch | when they apply | As before |
| Chat (Legends) | everyone | Heads off a black mood; else what they heard you did, or what is on their mind |
| Town (Legends) | grown | The town's worst need, its real shortages and what their own trade lacks, the season's work |
| Work (Legends) | grown, while the reeve has an ask open | The reeve's ask |
| News (Legends) | grown | Realm news, rumours, dear grain in a town near |
| Family (Legends) | someone with kin | Their family parchment |
| Court, Start a family, Part ways (Legends) | as the rules allow | As before |

**Cut (2026-12-11):** the four small-talk topics (How's your work?, Who lives here?, How's the weather?, Any advice?)
and their lines, and the Talk a while row added earlier the same day (business, yourself, gossip, what do you make of
me, town needs, this place, compliment).

## Folded in

- **Greetings say where you stand:** a stranger's hello the first time; then their regard when it is warmer or colder
  than neutral; else their mood when it shows; else one of four plain hellos (`TownChatter.greeting`).
- **An empty shop says why:** out of their product, no coin in the treasury to buy their inputs, no shop room of their
  own (`TownChatter.whyEmpty`), in place of a bare "sold out".
- **Town names the shortages:** the town's two worst shortages and the first their trade uses
  (`TownChatter.shortages`, `TownWants.shortages`), the same goods its errands ask for.

Lines: `exile_commons.topic.<what>.<n>`, counted in `town/ChatterLines`, checked by `TownTopicsTest`.
