# Boss finishers

Ian, 2026-12-03: "I'd like each boss to have finisher moves they can execute against the player as well." The player
side already has one (the Blades perk Execution: finish a staggered foe with a takedown). This is the boss side: every
boss has one finisher, a seize-and-kill it can use only on a player who is already spent. It is one shared mechanism
(`boss/BossFinisher`, run by `FrontierBoss`) with each boss's own look, its own death line, and its own way out,
which is always that boss's signature verb.

The rules below hold for every boss, so a plan only names its finisher. [BRIEF.md](BRIEF.md) points here.

## The shared rule

**Who.** Only a *spent* player: at or under a quarter of their max health (a third in Dissonant), standing inside the
boss's grip ring, in its line of sight, not in the grace window after a big hit (`AttackDirector`), and not spared
(below). Never in creative or spectator.

**The tell, the same for every boss.** The finisher has one tell on every rung, so a player who has seen one knows
them all:

- a **dark crimson ring** closes on the ground round the boss's grip point (a `GroundMark` in crimson dust; no other
  attack on the ladder is drawn in it), with a second ring filling out to meet it as the seize lands;
- the **marked player hears their own heartbeat**, quickening as the ring fills (only they hear it);
- the boss turns to them and plays its own reaching move.

The tell lasts 30 ticks on rungs 1 to 4, 26 on rungs 5 to 8, and 22 from rung 9 on.

**Four ways out before it lands.** Step out of the ring. Heal back over the line (a potion, a spell, a brew thrown
by a friend). Hit the boss hard: 3% of its max health from anyone between the mark and the kill makes it flinch. Or
work the boss's verb, which always frees (the tables below).

**The seize.** If the ring fills with the player still in it and still spent, the boss grips them: they hang at its
grip point, unable to move or jump (their view stays free and they can still swing), while it plays its finisher.
The hold lasts 60 ticks on rungs 1 to 4, 50 on 5 to 8, 40 from 9 on. It is the group's rescue window, and every way
out above still works in it: 3% of its health from anyone (the held player's own blows count), a heal over the line,
its verb, or breaking the part that grips (where it has one).

**The kill.** If nobody breaks it, the finisher lands on the hold's last tick and kills, with that boss's death line
("Ana was rung out by The Tolling Ring"). It goes through armor, shields and resistance. A brew or charm that cheats
death (anything that cancels the death event) still saves them: that is another road, not a hole.

**After.** A broken finisher staggers the boss for 40 ticks: it stands still and starts nothing. The freed player
drops where they hung, gets the 40-tick grace, and is spared any finisher for 30 seconds. Whatever happens, the boss
waits 20 seconds before its next finisher.

**Fairness, in brief.** Only one finisher is in flight at a time, and it counts against the director's two tells in
flight. It never starts during the reveal, a scripted scene, or a stand-down the boss is in (guttering, quenched,
staggered). It never starts mid-blow, and never on a player another tell is about to land on. Solo, the tell is
the way out, and in the hold the player is face to face with the boss: 3% of its health in their own blows frees them.
The death reads as the player's mistake: they were spent, inside a ring they could see, for over a second.

**Resonance.** Dissonant raises the line to a third of max health. Hollow adds nothing: each boss keeps its one
Hollow counter. The Recurrence uses each boss's own finisher.

## The finishers

Each row: the finisher's name, what the player sees, what grips them and how it kills, and what frees them besides the
shared ways out (its verb, and the part that grips, where it has one). **Built** rows are in code now; the rest land
with their fight, from this table.

### Ladder (rungs 1 to 10, Act 10 and Afterlight)

| Boss | Finisher | What happens | What frees them |
| --- | --- | --- | --- |
| 01 The Tolling Ring (**built**) | **Rung Out** | The Ring sinks over the spent player and they hang in its hoop under the bells. It tolls once as it takes them and once as it kills, a toll that only they are under. Death: "was rung out by" | Any bell knocked off frees (its bells are what grip). Jumping is no use: the toll they are under isn't on the beat. |
| 02 The Ooze Regent (**built**) | **Subsume** | It rears, its front gaping, flows over the spent player and gulps them back to its middle, where they hang beside the beating nucleus; then it clenches round them. Death: "was subsumed by" | Its verb: the held player is inside, so their own blows on the nucleus count, as do a diver's; 3% of its health from inside and it spits them out. |
| 03 The Splinter Matriarch (**built**) | **Spun Up** | From her web, the floor or a wall, her web shot binds the player in silk under her forelegs and she bites. Death: "was spun up by" | Its verb: snap any of her pegs (the strand she hangs from drops her too). She never reaches with no strand standing to snap. |
| 04 The Thrummother (**built**) | **Heat Ball** | She pipes and sends the swarm onto the spent player before her; it balls them where they hang and buzzes until it cooks them (as real bees ball a hornet). Death: "was balled by ...'s swarm" | Its verb in reverse: she dances the ball's count while it cooks, so any player's blow on her through the hold throws the count and the swarm scatters. Three blows on the ball itself break it too (the held player is inside it). |
| 05 The Mossback Engine (**built**) | **Rolled** | It rears over the spent player, comes down and rolls shut round them like a pill bug rolling up, and grinds them inside its plates. Death: "was rolled up by" | Its soft underside is turned inward while it is curled: the held player is inside, so every blow of theirs lands on it, and anyone else's that finds the flesh between the bands or the heart; 1.5% of its health there and it springs open (half what a flinch on the shell takes). It rolls nobody while it burrows, lies flipped, docks or spins. |
| 06 The Foundry Keeper (**built**) | **Cast in Place** | Its tongs clap shut on the player, lift them before its crucible, and it pours. Death: "was cast in place by" | Its verb: quench it (cold water on white-hot iron). Breaking its left tongs frees too. |
| 07 The Slag Regent (**built**) | **Hammered** | It pins the player to its chest door, which draws and roars, and brings the maul down. Death: "was hammered flat by" | Its verb: choke its draught (it gutters and drops them). Breaking the maul's head frees too. |
| 08 The Gale Orrery (**built**) | **Apogee** | A gust lifts the player into the eye above its rings and holds them there while the storm glass calls lightning down on them. Death: "was struck down at the apogee by" | Shatter the storm glass (it holds the storm that holds them). |
| 09 The Warden | **The Last Sound** | It lifts the player to its face and listens: their heartbeat is the noise. It roars point blank. | Its verb: someone else makes the loudest noise in the arena and it drops the player to turn on them. |
| 10 The Wither | **Tithe Taken** | Its three heads bite down on the player at once and drain the tithe they owe. | Its verb: bank a tithe at a Tithe Post, or touch the held player to take their brand. |
| 11 The Ender Dragon | **Carried Off** | It snatches the player and climbs, and lets go at the top. | Its verb: a harpoon in it during the climb and a crank on the winch bring it low, and they drop safely. |
| 12 The Gleam Consort | **Digested** | Its swallow, on a spent player, digests them within the hold instead of slowly. | Its verb: cut them out. The finisher is the same swallow, faster. |
| 13 The Sapper Leviathan | **Taken Under** | Its three jaws close on the player and it starts to pour back into the floor, dragging them down with it. Death: "was taken under by" | Its verb: dragging them down stretches it from the surface to its maw, so its seams are open; strike any one and it lets go. |
| 14 The Crane Foreman | **Clamshelled** | The bucket's jaws close on the player and lift them, and the wrecking ball draws back to swing into the bucket. Death: "was clamshelled by" | Its verb: make another head's strike cross the bucket's boom; the knot springs the jaws open. Cutting the bucket's hoses frees too. |
| 15 The Iron Harrier | **Stooped On** | It drops onto the player, pins them under its talons and drives its beak down. Death: "was stooped on by" | Its verb: anyone above its stall line and it cannot help itself: it lets go to climb after them (and stalls). |
| 16 The Escapement | **Stopped** | It locks time on the player alone, and its pendulum swings through them as it unlocks. | Its verb: walk the stopped moment. Strike its escapement wheel while the lock holds. |
| 17 The Crucible Wyrm | **Fired** | It coils round the player in kiln-glass beads and fires the coil white. | Its verb: ride it. Break the bead that holds them from its back. |
| 18 The Arc Tyrant | **Earthed** | It lifts the player as its lightning rod; the stroke comes down through them to earth. | Its verb: throw the target spire's breaker and the stroke takes the spire. |
| 19 The Prism Choir | **Held Note** | It sings one held note at the player until they ring like glass and shatter. | Its verb: turn a mirror to return the note to its bell. |
| 20 The Hollow Star | **Drawn In** | Its Draw pulls the player into the cube's face, where they are unmade. | Its verb: carry a star home during the draw, which breaks it. |
| 23 Kaplan, Lieutenant of Einhar | **Felled** | He pins the player to the deck under his boot like a log on the block, and raises his bearded felling axe over them. | Its verb: drop the floor under that foot (cut out the last key of its bay) and he is brought low, letting go. |
| 21 The Echoes: the Fall | **Foreseen** | It shows the player their own death three seconds ahead, a ghost of them falling where they stand. | Its verb: be somewhere else when it lands. The ring is the ghost's. |
| 21 The Echoes: the Chord | **Unison** | It sings the player's note with its own until the two cancel. | Its verb: the group stands together on the call, and the chord breaks. |
| 21 The Echoes: the Voice | **Last Word** | It speaks the player's name, and the word lands. | Its verb: strike the first voice before it finishes speaking. |
| 22 The Archon | **Counted Out** | He counts the player down; at zero the pods put them back to nothing. | Its verb: stand on the player's own mark (their put-back point) and the Count puts them back there instead. |
| 26 The Selenarch | **Hoof-Pinned** | It rears over the player and brings a forehoof down on them, then grinds them into the regolith. Death: "was hoof-pinned by" | Its verb: any push that moves it (a blast, a recoil round, a piston, a heavy hit while it rears, since rearing is light) lifts the hoof and skids it off. |

### Side bosses

| Boss | Finisher | What happens | What frees them |
| --- | --- | --- | --- |
| 24 Vohr Ym Terat (**built**) | **Curtain Call** | She draws her golden spike up out of her shadow, lifts the player on it and reaps along her shadow, over them. She reaches only for someone her shadow lies over, and never once the spike or her throwing hand is broken or in the Dissonant encore. Death: "took their curtain call with" | Her verb: move the light. Once her shadow lies off the held player for 5 ticks the reap takes nobody, she lets go and hangs Unpaid. Snapping the spike frees too. |
| 27 Anu | **Weighed** | He sets a spent player in his heavy pan and the beam brings it down on them, grinding them into the hall floor. Death: "was weighed by" | His verb: tip the scale; a blow to the feather side swings the beam up and the pan off them. |
| 28 The Dread Lich | **Entomb** | He points the staff and the nearest open lid drags a spent player under and shuts. Death: "was entombed by" | His verb: shut a *different* lid; the held player is thrown out of the grave. |
| 33 The Lich Lord (planned) | **Forgotten** | A cage of ribs closes on a spent player and they fade from the feet up while the others watch. Death: "was forgotten by" | His verb: anyone on their side stepping within 2 blocks breaks the cage. |
| 29 The Dread Queen | **Knighted** | She holds a spent player in the air on her sword as the court bows, then lets them fall on the dais. Death: "was knighted by" | Her verb: unseat any rider and the held player is dropped. |
| 30 The Hundredcar | **Overrun** | The head rears over a spent player with its crown spinning, comes down, and the train pours over them into the ground. Death: "was overrun by" | Its verb: break any open coupling on the train it is pouring from; the train lurches and the head drops short. |
| 25 The Concord Engine | **Fed to the Worm** | The Foreman's hook lifts the player off the yard and swings them to the Leviathan's maw, which takes them from it. Death: "was fed to the worm by" | Its verb: spring any one coupling while they hang (stall the Harrier, knot the booms, draw the worm to full stretch); the engine staggers and the hook lets go. Needs the crane on the collar: uncoupled, each engine uses its own finisher. |
| The Slider | **Ground Down** | It slides over the pinned player and back. | Its verb: mine the seam that trails it. |
| The Valkyrie Queen | **Judgement** | She lifts the player on her spear. | Her verb: block her flash (any player with a shield before her) and she is thrown off balance. |
| The Sun Spirit | **Scorched** | It draws the player into its heart. | Its verb: drive the ice crystal into it. |
| The Hand of Winds | **Thrown** | Its updraft throws the player to its perch and off. | Its verb: ride its blast up after them and strike it on the perch. |
| The Hand of Tides | **Drowned** | It holds the player under its water. | Its verb: strand it (lift it, shove it, or catch the ebb). |
| The Hand of Suns | **Stared Down** | It turns the player's face to its full flare. | Strike it from behind while it flares (the rest look away). |
| The Hand of the Meridian | **Snuffed** | It puts out every light round the player and takes them in the dark. | Its verb: keep a light on her. |

## Verb check

Every finisher is freed by its boss's own verb, so no two share a way out unless their verbs already do. The seizes
are distinct holds (hoop, gel, silk, swarm, curl, tongs, chest door, eye of the storm, and so on). Two near pairs,
kept: the Gleam Consort's finisher is its own swallow made faster, since its verb is already a rescue; the Echoes'
Fall uses no hold at all, because its verb is being elsewhere in time.

## In code (`exile-frontier`, `boss/`)

- `BossFinisher`: the state machine (spent check, crimson ring and heartbeat, the four outs, the hold, the kill and
  its death line, stagger, spare and cooldown). Entity events 100 to 103 (mark, seize, kill, break) play each
  boss's clip on its "action" controller and its part hitboxes. While a finisher runs, `FrontierBoss.windingUp()` is
  true, so the boss's own blows wait.
- `BossFinishers`: every built boss's finisher as data (name, ring, timings, clips, grip, gripping part).
  A new boss gets its finisher with one row there and one `finisher().free()` call where its verb lands; a boss
  with a stand-down of its own overrides `FrontierBoss.canFinish()` (the Keeper while staggered or planted, the
  Regent while guttering, the Matriarch with no strand standing or off her web, floor and walls).
- Death lines: `death.exile_frontier.finisher.<boss>` in `en_us.json`.
- `BossFinisherGameTest`: a spent player in the ring is gripped and killed; a healthy one is never marked;
  stepping out, healing, a hard hit, the gripping part and the verb each free them. `MatriarchGameTest`: from her
  web she grips a spent player under her, and a peg of another strand snapping lets go.
- The built four have their own clips (#2056, 2026-12-09): `finisher_mark`, `finisher_seize`, `finisher_kill` and
  `finisher_break`, composed from each boss's own key poses in `tools/textures/boss_drafts/boss_finishers.py` (run
  with `--write`, then `bosses.py`; the rig scripts that rewrite a choreography whole call it too). The mark is the
  move's wind-up, held; the seize ends on the grip and holds it through the hold; the kill pins the gripping bones
  where the seize left them (the Keeper's tongs stay shut while it pours); the break throws the grip open. Their
  effects are copied from the source clips, so each still lands in its own particles (`boss_particles/<boss>.json`).
  `BossFinisher` registers a `finisher_*` clip on the boss's "action" controller as it first plays it, so the boss
  classes list none. The Matriarch still borrows her web shot and bite; the Selenarch has its own.
