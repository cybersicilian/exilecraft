# Spell Flights and Inscriptions

A player can take an Ars spell from glyphs to a repeatable flight, practice on a local target, share it as an inscription and write it into a book. The [Spellbuilding guide](../../tools/wiki/player/guide-spellbuilding.md) covers controls and the six example builds. [Spellforging](spellforging.md) covers conditions, extra casts and binding.

## From the Book to the Range

Hold an Ars spell book in the main hand and press **F6** in the world. The control is **Open Spell Flights** in the Exile group. In the Ars editor choose **Flight** to bring a valid unfinished glyph sequence and its current name into the range. On a blank page the starting draft is **Greater Bolt**, with Projectile, Harm and Amplify. Select the page number to read its saved version again. Changing pages or choosing an example replaces the draft. Close to discard it. Only **Write** sends a write request. An occupied page, new ingredients or a pattern with seals requires **Seal** to confirm.

The range advances a local practice field at half or full speed. **R** starts again. **−** and **+** move the target by two blocks, from 4 to 32. **Dummy** stands still, **Moving** strafes, **Group** adds a weaker hostile and an ally, and **Cover** puts a wall across the direct path. Read the tick of an impact at the top of the range. Twenty ticks take one second at normal game speed.

The trajectory, target selection, swept collision, modifier order and art use shared code. The range illustrates payloads with color, sparks, ice and similar cues. It does not run an Ars resolver, simulate damage numbers, check claims, spawn entities, call arbitrary add-on code for effects or mutate the world. Real creatures have their own hitboxes, movement, equipment, immunities and alliances. The original Bolt with appearance alone still travels as an Ars projectile in play. Its practice path shows ideal aim without native spread.

## Forms

| Form | Behavior | Weight |
| --- | --- | --- |
| Bolt | Ordinary Ars shot. No extra mechanics by default. | 0 |
| Needle | Fast streak with a narrow contact radius. | 1 |
| Comet | A core with a fiery tail gains speed over time. | 2 |
| Disc | A rotating crescent turns back on contact or at the end of its outward leg. | 2 |
| Swarm | Three independently steering motes before a formation is chosen. | 4 |
| Orb | A slow sphere pulses near targets as it travels. | 3 |
| Lance | A beam extends from the origin and pierces up to three more creatures. | 4 |
| Serpent | A ribbon weaves ahead and probes alternate paths around obstructions. | 3 |
| Mortar | Gravity bends the shell down. Its burst delivers the payload to nearby targets. | 3 |
| Wisp | A hovering flame follows a target and quickens as it closes. | 3 |
| Vortex | A spiral pulls nearby hostile creatures along clear lines of sight. | 4 |
| Shard | Splits into crystal fragments on contact. | 3 |
| Mine | Travels briefly and suspends a sigil until a hostile approaches. | 3 |

## Modifier Order and Limits

Select up to eight modifiers. The editor swaps mutually exclusive settings. Saved and imported programs with conflicting settings fail validation. The number in parentheses is weight.

| Group | Controls |
| --- | --- |
| Trajectory | Spiral (1) widens its turns. Corkscrew (1) makes tight coils instead. Zigzag (1) cuts sideways. Wave (1) rises and falls. Boomerang (2) curves home. Gravity (1) pulls down. |
| Targeting | Homing (2) steers toward the closest visible target. Intercept (2) leads it. Seek Weakest (2) favors low health. Seek Hostile (2) filters out non-hostiles. Avoid Allies (1) skips allies. Chain (3) can bend twice toward another nearby target. |
| Behavior | Bounce (2) reflects twice. Drill (3) repeats a surface strike twice while the surface remains. Stick (2) waits six ticks at the contact. Pick one of these three. Pierce (2) carries through two extra creatures. Fragment (3) splits on impact. Orbit (2) circles the origin before flying ahead. Poison (2) coats Harm and needs a spider eye. |
| Timing | Fuse (2) bursts on impact or after 16 ticks. Pulse (2) releases a close beat every eight ticks. Accelerate (1) and Decelerate (1) oppose one another. Return (2) reverses at 18 ticks and replaces Boomerang. |
| Formation | Choose one of Fan (3), Ring (4), Helix (3), Wall (4), Scatter (3) or Constellation (4). Their initial widths are 3, 4, 2, 4, 4 and 5. Ring with Fragment or Shard puts six children around the split point instead. |

A formation sets the base width. Native Split adds lanes. Native Pierce, Sensitive and speed changes before the first effect affect flight. A lane can turn or stick, strike a target, continue by Chain or Pierce, or finish. Fragment children do not split again. The volley has at most eight initial lanes, twelve total paths, twelve successful impacts and 96 ticks. A parent stops after roughly 56 blocks of travel. A canceled impact cannot start new paths from that contact. A missing chunk ends a path. A dimension change, death or logout ends the owner's active shots.

A **mechanical** change adds one circle per four points of weight, rounded up, to a maximum of nine. The flat part of the surcharge is three Resonance per point. Add half the nonnegative base spell cost for each path beyond the first, two more shares for splitting and one more share for Chain or Pierce. Round the total fractional surcharge up once. A spell using both Chain and Pierce pays the shared extra share once. Reaching the shot or hit cap never creates a refund.

For **Dragonfly**, Projectile and Harm cost 25 before discounts. Swarm, Homing and Poison weigh eight. The extra charge is 24 for weight and 25 for the two extra paths. The displayed total is **74 Resonance**, circle 3. Both the native affordability check and actual debit include the same surcharge. The normal cost pipeline still handles equipment, dual casting and other adjustments. The spell's native glyphs supply damage and other effects. Poison follows a damaging Harm resolution on a living target. The spider eye is spent when the coating is written.

## Finish Ingredients

Each newly selected non-default setting costs one of the following loose items when written. Changing only a finish adds zero Resonance and zero circles. Keeping the current finish has no new cost. Reverting to plain gives no refund. A named, equipped, nested or data-bearing stack cannot pay. The held book is excluded. The required inventory includes the hotbar. Both dyes can name the same ingredient and then require two units.

| Setting | Choice and Material |
| --- | --- |
| Core | Crystal — amethyst shard. Flame — blaze powder. Skull — bone. Star — glowstone dust. Eye — ender pearl. Rune — lapis lazuli. Feather — feather. |
| Trail | Sparks — gunpowder. Smoke — charcoal. Ribbon — string. Lightning — copper ingot. Petals — pink petals. Stardust — glowstone dust. |
| Motion | Spin — iron nugget. Pulse — redstone. Flicker — flint. Shimmer — glow ink sac. Distort — slime ball. |
| Impact | Shockwave — quartz. Shatter — glass. Bloom — poppy. Implosion — ink sac. Dissolve — sugar. |
| Primary and Second | Any of the sixteen dyes, one per new color slot. |
| Blend | Fade — honeycomb. Rainbow — prismarine crystals. Solid is the default. |
| Sound | Whisper — paper. Crackle — fire charge. Chime — amethyst shard. Thunder — lightning rod. Hum — echo shard. |

## Inscription Format

**I** opens the inscription. The bottom control switches between runes and Latin. **Copy** takes the complete text, including sections on other pages. **Recall** reads the clipboard into a draft. The standard copy and paste shortcuts work here. Only these explicit clipboard actions read or change clipboard contents.

The first edition has a runic prefix **ᛝ·** and a plain-text prefix **E1-**. Both use one of 32 symbols per five signed weights. The rest of the inscription groups symbols in fives. A direct construction maps a spell to a one-hot address memory with five signed outputs per address. Reading an address selects its row. Each of 32 fixed threshold units tests a direction with a dot product and bias −4. The matching unit scores 1. Every other unit scores at most −1. The selected symbol uniquely recovers that row. This is exact integer weight-space programming with no training, external model, model download or inference service.

The first byte is the program version. Each page carries a name and an ordered list of glyph item IDs. The six built-in names and common glyphs use short indices. Other IDs retain their namespaces. The source is followed by the flight form, a count and the ordered modifier indices, then a presence mask and values for changed appearance settings. The optional final part carries the canonical weave followed by each referenced Touch page once, sorted by slot number. Repeated glyphs keep their positions. A little-endian CRC32 catches transcription errors. The program limit is 2,048 bytes before the check. Inputs over 4,096 characters, invalid padding, unknown opcodes, mismatched seals, unreachable strands or invalid names fail closed. The glyph and example tables and saved enum orders are append-only. Keep the first-edition test vectors stable.

The server decodes the program independently. It resolves only installed glyph items, validates the recipe and book limits, checks progression and prepares a copy of the book. It plans the full bill against current plain inventory before taking the first item. A change to the held slot, saved page or prior finish invalidates a stale quote. Preview and Recall carry no permissions. The format contains no commands, raw item data, owner, charge, payment receipt or appraisal.

A shared binding keeps the source page number and the ordered Touch references. The receiving book must fit the source and have empty or matching Touch pages. Write fills those pages and opens the Forge with the recalled pattern. Appraise and bind there. A regular parchment or deck card still carries the native Ars glyph spell. Flight settings belong to the book page. Changing the glyph sequence in Ars prevents a stale flight from attaching to the replacement.

## Verification

- Run the focused SpellInscriptionTest and FlightTest suites with the ordinary rules tests. The first checks the two Dragonfly encodings, unknown and damaged programs, every signed direction, variable lengths, repeated glyphs and shared Forge seals. The second checks collision, target choice, bounds, modifier composition, material matching, appearance invariance and geometry.
- Check the effective controls with the Skald keys check and the pack's keybinding tests. The world mapping is **key.exile_core.spell_flights** and the existing Scholar screen shortcut remains independent.
- In a disposable world try a failed payment, cancel a pending write, spend the exact bill, reopen the page, and compare a copied program with the recalled version and an intentionally damaged one. Repeat in survival below and at the required tier and circle. Keep a named ingredient and an off-hand item as negative controls.
- In order, capture Dragonfly, Black Sun, Winter’s Return, Fireworks, Thunderloom and Will-o’-the-Wisp in the editor, then cast the very same saved pages. Check silhouettes through contact, compare hit locations, inspect effects and verify that a cosmetic-only change leaves the actual cast charge unchanged. Record the game revision, jar hashes and any difference from the range.
