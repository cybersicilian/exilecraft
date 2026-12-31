# Spellforging

## Bind a First Spell

1. Hold a spell book in your main hand. Open the editor with **C** by default. Save **Projectile → Harm** as **Tempest Needle**. Use **Create** before changing slots.
2. Save **Touch → Harm** as **Stormbite** and **Touch → Conjure Magelight** as **Magelight** in two other slots. These are your seals. You can use the same seal on several strands.
3. Choose **Forge**. The title selects a saved Projectile spell. Choose **Stormbite** on the left. Add **Against Monsters** and **In Rain**. The gold thread passes through both wards before it reaches the seal. Click an attached ward to lift it.
4. Click the vessel to change **Sun Amber** to **Rain Pearl**. Click **Echo** twice to set three echoes.
5. Add a strand. Choose **On Ground** and **Magelight**. The first matching strand wins. Leave the last strand without wards for a fallback. An empty vessel on a matching strand stops that strand.
6. **Preview** tests imagined targets and weather without casting. Check the example with a monster in rain, then with clear skies, then on the ground. **Appraise** checks your glyphs and Arcana. Review the price and choose **Bind Spell**.
7. Select Tempest Needle in the ordinary book. Hold it in rain to store one drop every two seconds, up to three. Cast normally. Keep the same slot and book in hand until the echoes finish.

Your Projectile keeps its own effects even if no ward admits it. A ground strike can light the wall you hit. A monster hit in rain can release Stormbite once per stored drop. A creature hit in dry weather gets only the original bolt.

## Read the Threads

Choose a seal on the right to edit its strand. Click the selected seal again to cycle through eligible spells. The small minus lifts a strand from the draft. **Unbind** removes the enchantment after confirmation and leaves every saved spell in place. Closing the forge discards unbound edits. A book carries one weave. Reappraise and bind again after changing saved spells.

| Vessel | Echoes Available |
| --- | --- |
| Sun Amber | Always supplies the chosen number. |
| Rain Pearl | Holds three drops. Each successful echo spends one. |
| Blood Ruby | Reads missing health on impact. A slight wound gives one echo, more than one third missing gives two, and more than two thirds gives three. It takes no health. |

The chosen count limits every vessel. Up to three strands fit, each with up to three wards and three echoes. Each extra echo raises that seal’s required circle by one. The book checks the highest requirement when binding. Echoes begin on the tick after impact and continue twelve ticks apart. Changing books, losing the target or running short of Resonance ends the chain. Only one chain can run for a caster at a time.

## Price a Weave

R means Resonance. Pay for the original bolt normally. Each echo that fires pays its seal’s normal cost and the weaving fee. The peak estimate uses the most expensive path at full charge, before gear, skill and casting modifiers. Preview and appraisal spend no Resonance.

The fee starts at 4 R. Each additional strand multiplies it by about 1.68. Each additional potential echo multiplies it by about 1.41. Restrictive wards are free. The fee doubles for every 50 combined base Resonance above 50 and for every four additional native circles. For a Circle 1 bolt and seal costing 50 R together, one, two and three echoes on a single strand cost an extra 4, 6 and 8 R per echo respectively.

## Server Rules and Verification

The server obtains the held book, known glyphs, spell tiers, circle and fees itself. It uses the existing Jev service when configured through the world key interface or TYPESAFE_API_KEY. An appraisal sends registry IDs and bounded mechanics, never spell names, world data or player identifiers. Jev can adjust the calculated fee by one R in either direction. No key, timeout, exhausted budget or invalid response uses the local fee. A quote lasts one minute at 20 ticks per second. Binding stores the adjustment. Casting makes no remote calls.

The fee is the ceiling of four times two raised to the sum of the following terms, with the exponent limited to sixteen before rounding. Apply the appraisal last.

- 0.75 for each additional strand
- 0.5 for each additional potential echo on this strand
- The positive excess of bolt plus seal base cost above 50, divided by 50
- The higher native circle of bolt and seal minus one, divided by four

Run WeaveTest for the curve, malformed patterns, conditional paths and fallback answers. On matching clients and servers, check no-key play, a configured appraisal, two players with different books, an altered slot after quoting, a cancelled cast and a logout during the second echo. Verify reloading the book restores its threads and stored rain. A disabled Ars installation should load without the forge.
