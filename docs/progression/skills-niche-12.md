# Sense skills: Navigation and Self Awareness

Ian, 2026-12-03: "The top bar compass should evolve with the Navigation skill, of course, and fidelity about your
health, hunger, stamina, and mana should evolve with the Self Awareness skill."

**What they are.** Two skills that sharpen what the HUD tells you. The HUD's look stays the same (docs/feedback.md: no
words or numbers on it); what grows is how much each piece says. A new player still gets a working compass and four
working bars, only coarser: nothing is taken away that a player needs to stay alive. Precision (skills-niche-13.md,
the figures you read) and Observation (skills-niche-observation.md, what a look tells you) are the same family.

**Where the rules live.** `com.cybersicilian.exile.rules.sense.Fidelity` (libs/exile-rules, with `FidelityTest`) holds
every threshold. `skills/Senses` tells the client its levels (Navigation, Self Awareness and Precision) at login, on
respawn and when one changes (no tick cost), and pays the hurt act. The compass bar
(`exile_wilderness/client/CompassBar`) and the crown's vitals (`hud/client/HudPlate`) read `Fidelity` with those levels.
Acts: `exile/act_xp/niche.json` (`navigate`, `hurt`, `winded`).

**Where they nest.** Navigation under Wayfarer › Roads beside Exploration and Getting Lost (Getting Lost is the road
without a map; Navigation is the road with one). Self Awareness under Survivor › Endurance, beside Resilience and Last
Legs.

**Calls made with defaults** (no card needed; each is easy to turn):

- Party members' pips on the card stay as they are at every Navigation level: they are Social's (skills-niche-11.md).
- A felt bar rounds *up* to its step, so a bar with anything left never reads empty, and the warning ring a low bar
  gives comes from the true value. Untrained, you can't tell 30% health from 50%, but you always know when it's low.
- Air, the mount's health and the other thin rows stay exact: they are readings of things, not of you.
- The card's dimming at Near and Far measures against the server's base range (1,024 blocks), not the widened one.
- The branch perks act (#2120). Pilot's are `skills/NavigationPerks` with the compass card (Star Bearing and
  Back-Bearing known on the client through `FightSync`). Inner Ear's Steady Breathing and Last Reserves are the server's
  (`stamina/Stamina`); Gut Feeling, Pins and Needles and Body Clock are the HUD's (`hud/client/InnerEar`). Gut Feeling
  times the calories bar's own steps down, so its minute follows how hard you work; it pulses until the bar turns red
  (under 10%). Without Pins and Needles a status badge holds still to its end; with it, it flickers its last ten seconds
  (`mixin/EffectEndFlickerMixin`). Body Clock tints the diamond by the sun where you stand: gold at noon, amber at dawn
  and dusk, blue at night.

### Navigation

Below 20 the card shows north, east, south and west only, and drifts up to 12 degrees either side of the true heading,
settling as the level climbs.

- **Line:** "New skill: Navigation. You know roughly which way is north. Roughly."
- **Trained by:** travelling (on foot, by mount, boat or machine) with a compass carried or worn, in a world that has a
  north: XP every 50 m (the `navigate` act).
- **Unlocks:** 20 Waymarks: the compass bar shows the half-points, and the places you've found show on it as pips. 45
  Steady Card: the card stops drifting off the true heading and marks every 15 degrees. 70 Near and Far: a found
  place's pip is brighter the nearer it is. 99 Lodestone: the card holds north in every world, the Nether and below
  included.
- **Branch, Pilot:** 15 Star Bearing (at night under open sky, the card shows its cardinals without a compass) · 30
  Waymark (sneak and use a compass on a block to pin your own pip on the card, one at a time) · 50 Back-Bearing (where
  you last went down shows on the card) · 70 Homeward (your bed shows on the card wherever you are in its world) · 90
  Lead the Way (party members near you read the card as well as you do).
- **Bonus:** +100% distance found places show on the compass.

### Self Awareness

Below 20 the four vitals read in quarters.

- **Line:** "New skill: Self Awareness. You have a body, and it has opinions."
- **Trained by:** being hurt (XP by the damage taken, the `hurt` act) and running your stamina dry (the `winded` act).
- **Unlocks:** 20 Finer Feel: health, calories, stamina and mana read in eighths instead of quarters. 45 Close
  Attention: they read in sixteenths. 70 Exact: they read exactly. 99 Second Nature: each bar marks faintly where it
  will stand in five seconds.
- **Branch, Inner Ear:** 15 Gut Feeling (the calories bar pulses a minute before it runs low) · 30 Pins and Needles (a
  status effect's badge flickers a few seconds before it ends) · 50 Steady Breathing (stamina starts coming back half a
  second sooner) · 70 Body Clock (the crown's diamond tints with the time of day) · 90 Last Reserves (once a day, when
  your stamina runs dry, a quarter of it comes back).
- **Bonus:** +25% stamina regained.
