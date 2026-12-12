# The history of the world

Ian, 2026-12-01: "I would like there to be a lore-friendly calendar and history of events." This is the history,
dated in the Reckoning of the Fall ([../calendar.md](../calendar.md)). It is for the people writing the pack: it says
what happened, when, who in the world knows it, and how much of it the game writes down.

The voice rule holds ([the story](../inspiration/2026-11-29-story-acts-0-10.md)): nobody explains the story. The world
shows it, and the Chronicle only holds what someone in the world could have written down. What the acts reveal (the
Wake Hall's ledger at Act 4, the twelfth pod at Afterlight) never appears in the Chronicle before its act.

## How the history is kept

Four layers on one line of days, oldest first. Only the first is the same in every world; the rest are seeded.

| Layer | Years | Written by | In game |
| --- | --- | --- | --- |
| **Canon anchors** | Fixed dates below | The Founding Record's canon events and `legends/chronicle/calendar.json` | Yes: the Starfall, the Ring's fall, the Wake |
| **The Houses** (deep history) | 240 to 1 before the Fall | The realms' world turn, run at world creation from founding houses (realms R7, `libs/exile-rules` `realm/history`), writing its places to the site ledger ([../lore-generation.md](../lore-generation.md)) | Rules built and tested; run in a new world whose simulation is linked (#1421), not yet seen in a world |
| **The Sixty Years** | Years 1 to 60 of the Fall | The Founding Record (Legends `record/`): a few dozen figures of the order and the survivors, bound to real ruins | Yes, written into the Chronicle on a world's first start |
| **After the Wake** | Year 61 on | Every Legends system, and the calendar's Bellmorn lines | Yes |

## The eras

### Before the count: the Listening

Undated. The order of artificers learned to listen before it learned to build: "Copper sings if you strike it right."
The story proposal has the deep city's people teaching them, before the city made itself deaf (Act 6). The order kept
a count of years from its own founding; the Starwatch kept that count for it. No one uses it now.

### The Houses: 240 to 1 before the Fall

Settler houses found baronies on the land's regions; duchies and kingdoms rise, marry, feud and fall. Starwatch keeps
its towers as a landless order. This era is generated per world by the realms' own rules (four world turns a year),
so its kings, wars and ruins differ in every world. Its lines read "In the autumn, 212 years before the Fall, ...".

Fixed in every world: **the order's coppice** round the Foundry, as old as the Foundry, its hazel and sweet chestnut cut
on a fourteen-year round to feed the bell furnaces charcoal, its oaks left standing for bell frames, kept by a line of
woodwards ([../grove-of-einhar.md](../grove-of-einhar.md)). The Wake Road is the road its charcoal went up in carts.

Fixed in every world: **the Wandering Light** crosses the sky for generations. The Starwatch raise observatories to
chart it (their logs, `LandmarkLore`, date them 40 to 200 winters before the Starfall), and the Artificers pay for the
watching, wanting to tune its Resonance. The order works through the whole era, raising survey posts, workshops and
tuning towers with bells.

### The Fall: year 1

| Date | What happened | Who knows it | Chronicle |
| --- | --- | --- | --- |
| **7th of Reaping, year 1** (Starfall Night) | **The Starfall.** The Wandering Light fell into the Foundry and the stars came down with it; their Resonance sank into the ground. The order's masters watched it burn from the Foundry roof | Everyone: it is what the years count from | `record_starfall` |
| The same night | **The Tolling Ring** came down with the stars and went on ringing where it lay, "for a service no one remembers" | Everyone near it | `record_ring_fell` |
| The same night | **One star did not fall**: the Hollow Star. It has been drawing Resonance back out of the world ever since | The Starwatch; everyone else only sees a star | Never: the sky and the Starwatch show it |
| Autumn and winter, year 1 | The order's survey: posts raised facing the crater line, bells hung on towers and tuned to the Foundry's note | The order, and the villages that grew from it | The Founding Record |

**Maserrinth rang the stars down** (Ian, 2026-12-03, settling [#533](https://github.com/cybersicilian/exilecraft/issues/533) call 1): the Starfall was his doing.
By default he was a master of the order's bells, and the order named him **the Great Betrayer**; "A Measure of
Bells", which says the bells only measured Resonance, is the order's own account. The world shows it at the Vigil
and says it nowhere ([../stellar-cannon.md](../stellar-cannon.md)).

### The Sixty Years: years 1 to 60

Generated per world by the Founding Record, within these fixed lines:

- The order recruits from survivors who come in out of the wilds, then thins. Towers fall in storms, posts are left
  when a lamp's cell runs dry or a well goes bad, smiths and keepers die of the lung-cough and the hard winters.
- Survivors found villages "done with wandering". Their founders are named in the towns that still stand.
- The order's machines fail as the Hollow Star drains the Resonance they run on (Act 3 shows it: workshops seized
  mid-task, a log stopping mid-sentence).
- The furnaces are cut down to a heat that isn't wood's, stop asking for charcoal, and the colliers leave the
  coppice. **Einhar**, its last woodward, keeps cutting the round anyway.
- **Autumn of year 59: Einhar is buried under the first oak he planted, beside the Foundry road, and the order names
  the wood for him: Grove of Einhar** (`record_einhar_buried`, canon on a fixed day). His tally's last page leaves the
  near cant uncut, since "whoever comes out will want rods and fibre" ([../grove-of-einhar.md](../grove-of-einhar.md)).
- **Winter of year 60: the last of the order go down into the Foundry and seal the doors behind them**
  (`record_foundry_sealed`, the Record's last line). The seal stands one season before the Wake; how the Foundry
  sank and where the Descent goes are in [foundry.md](foundry.md) § Canon.

What the world shows from these years without the Chronicle saying it (each revealed by its act):

| When | What | Revealed |
| --- | --- | --- |
| Since the Fall | **The draw** (canon by the Welkin proposal's call, calls dashboard, 2026-12-12): the Welkin's islands float because their rock still holds the Resonance of the stars that fell, and the Hollow Star draws on it. Shown, never told: at night motes rise off the islands into the dark (`client/sky/TheDraw`) | Whenever a player stands above the clouds |
| Years 1 to 60 | The Dissonance: the ground goes sour where the Hollow Star pulls hardest | Act 2 |
| Years 1 to 60 | The order's three answers: heat that isn't Resonance (the Foundry, sunk and its furnaces cut down through the Undergarden to the Nether); silence (the deep city goes deaf and sets the Warden); a seal on the sky (the End, with the Dragon to keep it) | Acts 5, 6, 8 (story proposal, [#533](https://github.com/cybersicilian/exilecraft/issues/533)) |
| Years 1 to 60 | The Hollowed: settlers who lived through the Starfall and the drought after it. Their creed says the stars were stolen and the Hollow Star is only taking them back. They keep Hearthwatch as **the Taking** | Acts 1 to 7 |
| Years 1 to 60 | **The colliers go below.** Kaplan, Einhar's lieutenant and their master, takes them down after the heat, under the Nether to the Core ([../bosses/23-kaplan.md](../bosses/23-kaplan.md)) | Act 10 (Kaplan's Keep) |
| Autumn of year 59 | **Einhar's grave is empty** (Ian, 2026-12-03). The woodward goes below after his colliers, and Kaplan serves him still. The burial line is what the order wrote | Act 10 (Kaplan's Keep) |
| Years 1 to 60 (proposed) | **The Stellar Cannon**: the Archon's gun, built down the polar axis from a breech in the Core to a muzzle in the southern sea ([../stellar-cannon.md](../stellar-cannon.md)) | Act 9 (reaching it) |
| Years 1 to 60 | **The Vigil**: Maserrinth's acolytes settle round the muzzle to wait for the Cannon to fire, which they hold will be the end. They die waiting and wait still | Act 9 |
| Late in year 60 (proposed) | **The Archon seals the Wake Hall**: eleven chosen, their memories taken, sealed in pods fed by the relay pylons; himself in a twelfth pod under the floor, to wake when the Hollow Star falls | Act 4 (the Wake Hall ledger), Afterlight (the twelfth pod) |
| Before the Wake (proposed) | **Early wakers.** Some pods opened before the eleven's time; their wakers made the cold camps by the south door and did not last | Act 0 (the cold camps). Whether they were earlier Iterations waits on [#533](https://github.com/cybersicilian/exilecraft/issues/533) call 2 |

### After the Wake: year 61 on

| Date | What happens | Chronicle |
| --- | --- | --- |
| **The world's first day** (the 1st of Thaw, year 61, unless the seasons start elsewhere) | **The Wake.** The pods of the Wake Hall open, and strangers walk out with no memory of who they were | `the_wake` |
| Every 1st of Thaw | **Bellmorn**: the bells of every town ring in the new year | `year_rung`, or `year_unrung` with no town yet |
| As players reach them | The boss rungs fall, towns are founded and sacked, people are born, marry and die, raids and invasions come and go | Every Legends system |
| When the Ender Dragon dies (Act 8) | **The Second Starfall**: the seal on the sky breaks, stars fall again and make the four Reaches | The boss's line |
| When the Stellar Cannon fires (Act 10) | The Vigil's dead go up with the shot as ash; the city stays empty | The flag `exile_frontier:cannon_fired` |
| When the Hollow Star falls (Act 10) | The sky fills with stars. Afterlight follows | The boss's line |

These dates are the players' own. Two worlds share the years up to the Wake's anchors and nothing after it.

## Writing more history

- **A new canon anchor** goes in the Founding Record (`FoundingRecord.run`, an `eventOn` on a fixed date) with its
  line in `legends/chronicle/record.json`, and in the tables above. Only things a townsperson could have written down.
- **The deep history** ([#1421](https://github.com/cybersicilian/exilecraft/issues/1421)) writes itself: each turn's events of
  salience 50 and up (`legends/realm/ages.json` `told`), dated to the first day of their season, as kinds `realm.*`
  (`legends/chronicle/realm.json`). A new event kind needs a line in `Annals` and a template there.
- **Lore books** quote dates as the world writes them: "the 7th of Reaping, year 1 of the Fall", "the sixty-first year
  of the Fall". A book is written in a year; say which if it matters.
