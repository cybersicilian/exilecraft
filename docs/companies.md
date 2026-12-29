# Companies: parties, houses and the rubber band

Players band together in two ways (Ian, 2026-12-02, by card): a **party** on the road together and a **house**, the
players' guild. Members are **characters**, not accounts (docs/characters.md): another character of the same account is
someone else, and a sleeping member stays in. A character is in at most one party and one house.

## Forming: the same gesture back (#262)

Look at another player, **sneak and press the Ledger key** (J). That offers them a place; they do the same back within a
minute to accept. No menu. A banner tells each side what happened. (Sneaking with no player in view, the same key turns the quest tracker's view instead, #2683.)

- **Party:** any member brings someone in. A party of two is made by the first acceptance; the one who offered leads.
- **House:** hold up the house's banner (any banner, in either hand) as you reach out. Only officers and the leader bring
  people in.
- The gesture back takes up every offer that person made you, party and house alike.

## The party

| Shared | How |
| --- | --- |
| No friendly fire | A member's hit, shot, minion or pet does another member no harm. |
| Kill XP nearby | A foe killed by a member pays every other member within `shareRange` (48) half the foe's health × 4 XP, in the combat skill of what they hold (a gun Gunnery, a bow Archery, a weapon its class, else Warrior). |
| Map and compass | Same-dimension members update each second on the compass bar, minimap, atlas and Ledger map. Open **M** and press **F** to frame the party. Hover a diamond or edge pointer for names and distances. **Space** returns to you. **P** or middle-click pings explored ground for 15 seconds. With Waymark, Shift-click to [share an atlas pin](worldgen.md#maps-and-the-atlas). |
| Progress | A criterion of the act and trade tabs (`ProgressTabs`) one member earns, every member earns; those away on their return. Joining merges: everyone gets the union. Leaving keeps what you earned. |
| Bounties | A raid leader's bounty (Bounty Hunting) pays every member near the body. |
| Asks (#1847) | A shared ask (a bounty, hunt, undertaking or clear) credits every member within `shareRange` of where it was met: a town hunt's head counts on each member's own promise of that hunt, as a cleared place does. Goods handed in (relief, deliveries, errands, commissions, callings) credit whoever handed them. One rule, `Ask.share` read through Core's `Asks.credited`. |
| Team | Members are on one vanilla scoreboard team (`party_…`, `PartyTeams`), so whatever asks "allied?" sees the party: area blows, spells and verbs spare members, Superb Warfare's IFF marks them, crime's Share and Divide the Spoils count them. Teams are the account's, so the awake character's party decides. An admin's `/team` stands, and a party's team opens no locks (a house's members do). |

At most `size` (8) characters. The leader hands the lead to someone (Ledger), and when the leader leaves, the highest
rank left leads, the eldest among equals. A party of one ends.

## The house

The players' guild is the realms design's player house (docs/realms.md § The player house): one record with a name, a
banner, ranks and members. Its climb through the realm's ranks (R8, #1441) is that design's.

- **Founding:** hold a banner, open the Ledger's Company page, **Found a house**, type its name, Enter. Names are unique
  on the server, ignoring case.
- **Ranks:** leader, officers, members. The leader makes officers, hands the lead to an officer (becoming one), and
  renames the house or raises a new banner (the one held). Officers bring people in and put members out. Leaving or
  being put out is from the Company page; the leader may disband the house.
- **Shared locks:** every lock a member fitted opens to every member (`Locks.keyHolder`). A chest locked by any member
  is a house chest.
- **Shared homes:** a member may make their home in a building a housemate made (`OthersBeds.theirs`), and a night in a
  housemate's home is a night at home (`Sleep.sleptAtHome`).
- **Purse:** at a town's ledger, sneaking, a member pays coins into the house's account there (`CoinItem`), and an
  officer or the leader draws it with the drawer (`TownLedgerBlock`). The account is keyed by the house's id.
- **Progress:** shared like a party's (above).
- **Name:** the house's name follows a member's in the tab list and on their nameplate, «in gold».
- **Banner on the cloak:** a member wearing a plain cloak (one with no pattern of its own) shows the house's banner on
  it, colour and patterns; a cloak with its own design keeps it. You choose by the cloak you put on (#1848).

## The rubber band (server setting)

A party member may get only so far ahead of the party's average character level (members' last-seen levels, the
viewer's own included): the **ceiling** is the higher of average × (1 + `lead`) and average + `minLead`. At or past it,
every skill award goes into a **cache for that skill** instead of the skill: the character levels no further by its own
XP. The HUD ticker shows held XP muted. With headroom again (the party caught up, or the member left), each award in a
skill pays back `payback` (50%) of itself more from that skill's cache until it is spent. The cache never adds XP of its
own; it only makes the character level faster later. Alone, nothing holds. The Ledger's Company page shows the ceiling
and the XP cached.

## Settings

`<world>/serverconfig/exile_core-companies-server.toml`:

| Key | Default | What |
| --- | --- | --- |
| `party.size` | 8 | the most characters in a party (2 to 32) |
| `party.shareRange` | 48 | blocks within which members share a kill and a bounty |
| `rubberBand.on` | true | hold members who get too far ahead |
| `rubberBand.lead` | 0.25 | how far past the average a member may go, as a share of it |
| `rubberBand.minLead` | 5 | levels of lead always allowed |
| `rubberBand.payback` | 0.5 | the share of each award paid back from the cache |

Character slots per player are in `exile_core-characters-server.toml` (docs/characters.md § Settings).

## Code

- Rules (pure, tested): `libs/exile-rules/.../rules/company/` — `Company` (members, ranks, banner, shared criteria),
  `Companies` (the index and offers), `RubberBand` (ceiling and split). Tests: `CompanyRulesTest`.
- Exile Core `company/`: `Fellows` (lookups, the gesture, the Ledger's verbs, views, tab names), `FellowEvents`
  (friendly fire, kill share, shared progress, marks), `Band` (the cache, hooked in `ExileXp.award`), `CompanyRegister`
  (SavedData `exile_core_companies`; offers are not saved), `CompanyConfig`, `CompanyNet`, `CompanyView`;
  `company/client/` (`CompanyClient`: the view, marks, every player's house for cloaks and nameplates; `HouseNameScreen`); the Ledger page is `ledger/client/CompanySpread`.
- Hooks elsewhere: `Locks.keyHolder`, `OthersBeds.theirs`, `Sleep.sleptAtHome`, `CombatEvents.shareKill`,
  `Ledger.held` / `Gain.held`, `PartyTeams` (the party's scoreboard team, kept by `Fellows.refresh`), `LedgerClient` (the gesture), Commons `CoinItem` and `TownLedgerBlock` (purse), Legends
  `RaidManager` (bounty), Wilderness `CompassBar`, `Minimap` and `AtlasScreen` (marks), `CloakLayer` (the house banner on a plain cloak).

## Limits

- Not booted yet (Ian runs tests himself): the GameTest for shared progress in #262 is still to write;
  `CompanyGameTest` covers shared asks and the party team.
- Questlines (`Undertaking`, Exile AI #1649) don't exist in play yet; when they do, their stages credit through
  `Asks.credited` like hunts. No source makes bounty asks yet either.
- The bridge to the realm model's `House` record (rank climb, seat) is #1849.
