# Talking with townsfolk

Ian, 2026-12-11, first "we also need vastly more dialogue options", then, seeing the result: "simplify NPC menus,
please. Don't just have dialogue for the sake of dialogue." So the rule for the talk box (Exile Core `cue/Talk`) is:
**a button does something or tells the player something they will use; anything else goes.** Information rides on
what is already there (the greeting, the shop, the town reply) instead of adding buttons.

## Without a shared language

Crouch and use the main hand on an awake townsperson within reach. These gestures happen in the world.
Empty-hand controls for pickpocketing and family orders stay free. Gifts, a guard's stop, a witness's accusation and other pending business keep priority.

| Main hand | Gesture | What happens |
| --- | --- | --- |
| Stick aimed at feet | Make way | A free adult tries one safe step to the side or, in a narrow passage, away from you. Guards and hired fighters keep their posts. |
| Stick aimed at upper body | Point at their hands | A worker shows example materials or a tool, then the product above their head. Only you see the demonstration. It shows the trade, without specifying a crafting recipe or moving stock. |
| Bandage | Dress a wound | One unmarked bandage restores up to two hearts. The life dial shows health after treatment. You keep the bandage if no health is restored. |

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

## Refusals (2026-12-11)

Ian, of the Ledger line "A resident in Witchshaw won't serve you yet: waiting for you to be wary with them": "this
doesn't make sense". The line slotted the raw regard tier of the trade floor into a template. Now a refusal reads like
every other line here, useful or gone (`world/RefusalNotes`):

- **Ledger Diary:** who (their Legends name and trade, "Wren the Farmer"; a specialist by their own name), the town,
  why, and what to do. Below the trade floor (wary, the floor every townsperson keeps, `ServiceGate.NOT_HOSTILE`) the
  why is **prejudice** when their people's first impression of your kind is already below it (an Illager starts at -60)
  or a **grudge** from your own deeds (theft, harm, a broken order, an affliction seen). The ways: a gift they like,
  named when Legends knows it (hand it to them; gifts work even while they refuse you), the asks on the notice board,
  goods when the town runs short, or standing with the town against raiders and escorting its caravans (grudges also fade a point a day); and how far there is to go (a couple, a few or many good turns). A specialist's
  `min_relationship` gate, an objective (its advancement title) and a town-stock gate each have their own line.
- **At the counter:** the resident says it in their own voice ("I don't deal with your kind. Not yet."), and a grimy,
  sick customer now hears why they are turned away instead of nothing.
- **A won-over prejudice stays won over:** feelings fade toward the first impression, which for a prejudice is below
  the floor, so a player who won someone over was refused again a day later. Once brought up to wary, a prejudice now
  fades only to wary (`Settlement.drift`).

**Ways to win someone back, all live in code (checked 2026-12-11):** a liked gift handed over (+5, once a day each,
Legends `FolkHooks.onInteract`, which runs before the refusal); a notice-board ask met (+8 to everyone in town,
`ReeveHooks`); relief brought in a shortage (+12, `ReliefHooks.closed`); defending the town or its caravans (+10,
`RoadsManager`, `CaravanRoads`); attending a wedding or funeral (+3, `Occasions`); and time, for a grudge (one point
a day back toward the first impression). Talking, trading and courting need them to serve you first.
