# Sense skill: Precision

Ian, 2026-12-03: "I'd like a 'Precision' skill. The higher your precision skill, the more precise of numbers you'll
read in the UI. At low levels, it'll say 'ish'."

**What it is.** The third Sense skill, beside Navigation and Self Awareness (skills-niche-12.md): those two sharpen the
HUD, Precision sharpens the figures on cards and pages. An untrained figure keeps one significant figure and says so
("+7.5 Attack Damage" reads "+8ish Attack Damage", "1,234" reads "1,000ish"); a trained one reads as written.

**Where the rules live.** `com.cybersicilian.exile.rules.sense.Figures` (libs/exile-rules, with `FiguresTest`) holds
the thresholds, the rounding and what counts as a figure in a line. `skills/Senses` tells the client the level with the
other two. `skills/client/PreciseCards` rounds the figures on item cards as they are drawn (`RenderTooltipEvent.
GatherComponents`), adds Fine Print's wear line, and asks the server for study XP; `skills/Precision` pays it and the
flat bonus. The Ledger's skill pages read their XP figures through `Figures.read`. Act: `exile/act_xp/niche.json`
(`read_figures`).

**Where it nests.** Under Scholar › Study, beside Stargazing and Teaching: reading the world closely.

**Calls made with defaults** (no card needed; each is easy to turn):

- Figures round where they are drawn, never where they are kept. Anything that reads a card's text (gear comparison,
  another mod) still reads the true figure, so an untrained player's comparison marks are right, only shown rounded.
- Plain rounding, never a roll: the same figure always reads the same, and nothing flickers.
- Rounding keeps significant figures and never adds decimals: 137 reads 100ish, then 140ish, then 137.
- A name's number stays as written at every level: "Tier 3", "Act 2", "Level 45", "Mk2", ordinals, clocks and ids.
  So do stack counts on slots and what an instrument reads (the instrument roll and the compass bar have their own
  precision, Readings and Navigation). A figure on a card is only ever read rounded: what you pay or are paid is exact.
- Item cards, the Ledger's skill figures, the look-at panel (health and armour written as figures, growth, breeding
  and progress text: `compat/jade/LookAtFigures`, after Observation's mask), the Bestiary's drop chances and a
  creature's health, armour and blow, the Home pages' scores, and a part-full bucket's mB gauge all read through
  `Figures` (#2142). Hearts, armour icons and bars are pictures and stay as drawn, and a Jade progress bar's own label
  stays as Jade writes it. The trial screen (`/exile trial`) stays exact: it is the balance bench, read against the
  fight JSON it copies, not a screen of the character's.
- Study XP needs the item in your inventory, once per kind of item per in-game day, so leafing through a recipe viewer
  or the creative tab teaches nothing.
- The branch perks act (#2141): Rule of Thumb (client `skills/client/RuleOfThumb`), Exact Change (Commons' `Market` and
  `ShopLots` round the customer's way), Measure Twice (a 10% chance each ingredient in a brew or a chemist's batch is not
  used up), Dead Reckoning (`InstrumentRoll` keeps the last fix, `Readings.keepsFix`) and Hairline.
  The fixed unlocks, the XP and the flat bonus act now.

### Precision

Below 20 a figure keeps one significant figure and says "ish".

- **Line:** "New skill: Precision. Numbers are more of a vibe."
- **Trained by:** reading a card with figures on it for an item you carry (the `read_figures` act): once per kind of
  item per in-game day.
- **Unlocks:** 20 Ballpark: figures keep two significant figures, still "ish". 45 Dead On: figures read exactly. 70 Fine
  Print: a tool's or a piece of gear's card shows how much wear it has left. 99 Splitting Hairs: comparing gear shows
  each difference as a share too (+12%).
- **Branch, Measure Twice:** 15 Rule of Thumb (sneak and look at a block to read how many blocks away it is) · 30 Exact
  Change (a merchant's price is never rounded in their favour) · 50 Measure Twice (a brew or a chemist's batch wastes 10%
  less) · 70 Dead Reckoning (the instrument roll keeps your last fix for a minute after the sky closes) · 90 Hairline
  (a hit that leaves a foe with under 2% of its health finishes it).
- **Bonus:** +10% critical hit damage.
