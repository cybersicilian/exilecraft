# The dialogue script

Ian, 2026-12-11: "start making a dialogue script for all the core bits in the game", and the same day, of the talk box:
"simplify NPC menus, please. Don't just have dialogue for the sake of dialogue." So this script holds only lines that
**do something or tell the player something they will use**: a pointer to the next place, a tell before a blow, what a
milestone changed and what the next one wants. No colour lines, no small talk, no recap.

One file per act ([act 0](act-00-landfall.md) to [act 10](act-10-reaches-and-hollow-star.md), and
[Afterlight](afterlight.md)); what runs across every act is below. Each act lists its **core moments** (the act's
opener and closer, its key encounters, its boss, the town's part in it), **who speaks**, the line, what it carries,
and its status:

- **wired**: the line is in a lang file and something in the game says it;
- **script**: written here, not yet in the game; the issue that wires it is named.

## The rules every line keeps

1. **It carries something** (townsfolk-talk.md): a place, a way in, a tell, a need, a change. If removing it loses
   nothing the player can act on, it goes.
2. **It is diegetic** (diegetic-feedback): said aloud as a bubble over the speaker (`cue/Words.say`), in a talk box
   ([townsfolk-talk.md](../townsfolk-talk.md)), carved, or written on a page. Never an action-bar line, a title card or
   a narrator.
3. **Nobody explains the story** (the voice rule, [lore/history.md](../lore/history.md)). A line can point at the
   Foundry's door; it never says what the artificers did. What an act reveals is never said before that act.
4. **Machines don't talk.** The Tolling Ring, the Mossback Engine, the Keeper, the Regent, the Orrery, the Warden, the
   Wither, the Dragon and the war engines say nothing. Their moments are spoken by **witnesses**: the Caretaker's "what
   is still out there", a town's News, a tuner's log. Only bosses that think speak: the Archon, Kaplan, Anu, the Dread
   Lich and Queen, Vohr Ym Terat. Their lines are tells.
5. **Speakers speak their own tongue** ([languages.md](../languages.md)). A foe of another people barks in its tongue,
   so a fluent ear hears the warning and a stranger hears noise; that is a reason to learn one. Buttons, prices, names
   and every page that gives a bearing stay in the player's own words.
6. **Short.** One or two sentences; a bubble shows four rows.

## Who speaks, and where it lives

| Speaker | When | Data | Code |
| --- | --- | --- | --- |
| The Caretaker | in the Wake Hall: greeting, its questions, "What is still out there?" | `exile_frontier/exile/dialogue/caretaker.json`, `exile_frontier.caretaker.talk.*` | `CaretakerEntity` (Dialogues.Host; facts `returned`, `many`, `flag:<world flag>`) |
| Townsfolk | the talk box: greetings, shop, Town, News | `exile_commons.topic.*`, `exile_commons.greet.*` | Commons `world/TownChatter`, Legends' topics |
| A town, at a milestone | the day it grows or shrinks a tier | `exile_commons.milestone.*` | Commons `world/TownCrier` (called from `DailyTick`) |
| Townsfolk and foes of a people | muttering near a player they haven't noticed | the tongue's `mutters` (`exile_core/exile/tongues/*.json`), `exile_core.mutter.<tongue>.*` | Core `tongue/Hearing.mutter` |
| Speaking foes and thinking bosses | a fight's moments: `sighted`, `below_<percent>`, `slew`, `death` | `data/<ns>/exile/barks/<entity>.json`, `<ns>.bark.<entity>.<moment>.<n>` | Core `cue/Barks` |
| Specialists | their own trees | `data/<ns>/exile/dialogue/<id>.json` | Core `cue/Dialogues` (any `Talker` + `Host`) |
| Pages | lore books, letters, carved text, landmark books | `Words.read`, `Words.letter`, `TongueBooks` | Core `cue/Words`, `tongue/TongueBooks` |

**Line files.** A tongue's whole lines, in its own grammar, are in
`mods/exile-core/src/main/resources/assets/exile_core/tongues/<tongue>.json` (a lang key to the line), written by
`python3 tools/conlang/tongue_lines.py` from `tools/conlang/tongues/<tongue>.txt` and the lang files (`--check` fails
when stale). A key in its file is heard whole, in that tongue's word order, rather than word for word in ours.
Rerun the tool after adding a mutter or a bark for a tongue's speaker.

## Across every act

### Town milestones (wired)

Said by the townsperson nearest the hall, to whoever is in earshot, on the day the tier changes
(`exile_commons.milestone.*`). Each says what the change does and what the next tier wants (`economy/Tier`).

| Moment | Line |
| --- | --- |
| Grows to a village | "%s is a village now. The hall keeps the land round it awake, and a deed can hold an outpost. A town wants fifteen of us, a mill and a smithy." |
| Grows to a town | "%s is a town! The hall keeps more of the land awake. A city wants thirty of us, a train station and a powered workshop." |
| Grows to a city | "%s is a city. The hall keeps the most land awake it can, and every outpost keeps the land round it too." |
| Shrinks | one line per tier, naming what it lost and what it would take back |
| First specialist | "%1$s just moved into %2$s. A specialist knows trades the rest of us can't teach — check their stall or ask them for lessons." |
| First room judged | "Our first %1$s is roofed and judged in %2$s. Folk with a room of their own settle in and work to full craft." |
| Link built | road / dock / rail / train announcements per endpoint (`exile_commons.milestone.link.*`), each naming what travel or freight opens |
| First train station | "%s has its first train station. Link it to another station and haul whole cargoes by rail." |

### Speaking foes (wired)

| Speaker (tongue) | Moment | Line | Carries |
| --- | --- | --- | --- |
| Evoker (Hollowtongue) | sighted | "Teeth, up from the ground!" / "Rise, teeth! Under its feet!" | fangs are coming: move |
| Evoker | below 50% | "Blades, wake! To me!" | vexes are coming |
| Vindicator (Hollowtongue) | sighted | "Axes! Close on it before it runs!" | it will rush you |
| Pillager (Hollowtongue) | sighted | "Bows! Stranger on the road!" / "Loose when it stops moving!" | keep moving |
| Piglin (Cinderspeech) | sighted | "No gold on it. Take it!" | why it turned: wear gold |
| Piglin brute (Cinderspeech) | sighted | "Gold or no gold, the brute takes you." | gold won't help |
| Enderman (Between-speech) | sighted | "You looked." / "Looking is taking. Now I take." | why it turned |

### Starting tongues

Every character speaks the common tongue; every species but the Adami is born to at least one other
([languages.md](../languages.md) § Born to it). The creation sheet's species card says which ("Speaks the common
tongue, Hedgespeech."), and townsfolk of a species mutter in theirs.

## Calls for Ian

Collected in [DESIGN-CALLS.md](../progression/DESIGN-CALLS.md) § Dialogue (2026-12-11), with the defaults applied.
