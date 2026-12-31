# Spellforging

## Bind a First Spell

Start with two saved pages, one thread and one Sun Amber setting. Pick one of these tests. Both fit a 100-point Resonance bar at base prices with local appraisal.

| Test | Touch Spell | Ward | Cost on a Match |
| --- | --- | --- | ---: |
| Starter glyphs only | Touch → Harm (Stormbite) | Against Monsters | 25 + 20 + 4 = **49 R** |
| A visible light on a wall | Touch → Conjure Magelight (Magelight) | On Ground | 25 + 30 + 5 = **60 R** |

The steps below use the wall test. For the first row, skip learning Magelight, save Stormbite instead and use Against Monsters. Watch the Resonance spent on the follow-up. A target’s brief immunity after a hit can make damage alone an unreliable way to count hits.

1. Follow [Prepare Your First Book](../../tools/wiki/player/guide-spellbuilding.md#prepare-your-first-book) at Act 3 and Arcana 15. Projectile, Harm and Touch are starter glyphs. For **Conjure Magelight**, pick a Sunwort Bloom from an open flower in full sun and bring a lantern to the Scribe’s Table. Select the glyph for 3 Resonance, supply both items, then use the finished glyph to learn it.
2. Infuse string in a Resonance Pool for **Resonance Infused String**. For Sun Amber, use **Fire Essence** from the pool recipe below or **Beeswax** from pressed combs. Keep both supplies plain and loose in your inventory or hotbar, outside your selected slot.
3. Hold the book in your main hand and open it with **C** by default. Save **Projectile → Harm** as **Tempest Needle** and **Touch → Conjure Magelight** as **Magelight** in separate slots. Choose **Create** before leaving each slot.
4. Choose **Forge**. Select Tempest Needle with the title and Magelight from the Touch spells. Choose **On Ground**. Leave **Sun Amber** and **Echo ×1** in place.
5. Open **Preview**. A Monster receives the bolt alone. Switch to Ground to see the light follow the bolt. Choose **Appraise**, check the bill, then **Bind Spell**. Preview and appraisal are free. Binding spends the listed items.
6. Select Tempest Needle in the book. Stand back and cast at a wall with clear space on the near side. Stay on that page until the light appears. At base prices the bolt costs 25, the seal 30 and the weaving fee 5. A hit that fails the ward costs only 25. A Jev appraisal can change the fee by one.

## Supply the Forge

Each new strand needs one thread. Each strand needs one vessel setting. Choose one item per unit from the corresponding row. Pool costs below come out of the pool, separate from the cost to cast.

| Supply | Accepted Items | One Way to Get It |
| --- | --- | --- |
| Thread | Resonance Infused String or Arcane Cloth | Infuse string in a Resonance Pool for 1,250 Resonance to make Resonance Infused String. |
| Sun Amber | Beeswax, Amberwax or Fire Essence | Infuse a Resonance Gem in a Resonance Pool over a Magma Block for 20,000 Resonance to make Fire Essence. |
| Rain Pearl | Water Essence or Resonance Pearl | Infuse an Ender Pearl in a Resonance Pool for 6,000 Resonance to make a Resonance Pearl. |
| Blood Ruby | Cinnabar Root or Congealed Blood | From Act 5, use salt and 500 LP at a tier-one Ara Vitae for two Congealed Blood. |

Hover over the appraisal or binding button to see the bill. Named items, equipped gear, offhand stacks and contents of containers cannot pay. If the stock changes, check the exact items again. A rejected payment should leave both the inventory and binding intact.

Reordering existing settings or changing only wards, seals or echo counts costs no new materials. Changing Sun Amber to Rain Pearl costs one Rain Pearl setting. Removing a strand or unbinding gives no refund. Edit the existing weave to reuse its materials.

## Add a Rain Branch

1. Start with the wall test. Save **Touch → Harm** as **Stormbite** in a third slot. Reopen the Forge. Keep the Magelight strand with **On Ground**. Choose **+ Strand**, select Stormbite, then add **Against Monsters** and **In Rain**.
2. Click the new strand’s vessel to change Sun Amber to Rain Pearl. Keep **Echo ×1** for a smaller cast. To try three echoes, click **Echo** twice. Check the seal’s circle and your available Resonance before binding.
3. Preview a monster in rain, a monster under clear skies and a wall. The two strands are mutually exclusive. Reappraise and check for one additional thread and one Rain Pearl setting. Confirm the replacement when prompted.
4. Hold the book in rain to store one drop every two seconds, up to three. Select Tempest Needle and cast at a monster in rain. Keep the same slot and book in hand until the echoes finish.

At base prices with three echoes and local appraisal, a monster hit in rain can spend **127 Resonance**. The bolt costs 25 and each of three echoes costs 20 plus 14. A full 100-point bar alone cannot cover that sequence. Three echoes raise the seal to circle 3. Arcana governs binding and Channeling governs casting. Each skill reaches Circle 3 at level 25. Levels 13–24 allow it as a one-circle overreach. With one echo selected, the same two strands cost 52 for the rainy hit. The ground hit uses the separate Magelight strand. If you keep only the rain strand, three echoes cost **109 R** in total. An empty matching vessel stops that strand, even if a later strand could match.

## Read the Threads

Choose a seal on the right to edit its strand. Click the selected seal again to cycle through eligible spells. The small minus lifts a strand from the draft. **Unbind** removes the enchantment after confirmation and leaves every saved spell in place. Closing the forge discards unbound edits. A book carries one weave. Reappraise and bind again after changing saved spells.

| Vessel | Echoes Available |
| --- | --- |
| Sun Amber | Always supplies the chosen number. |
| Rain Pearl | Holds three drops. Each successful echo spends one. |
| Blood Ruby | Reads missing health on impact. A slight wound gives one echo, more than one third missing gives two, and more than two thirds gives three. It takes no health. |

The first matching strand wins. Leave an unconditional fallback last. The chosen count limits every vessel. Up to three strands fit, each with up to three wards and three echoes. Each extra echo raises that seal’s required circle by one. The book checks the highest requirement when binding. Echoes begin on the tick after impact and continue twelve ticks apart. Changing books, losing the target or running short of Resonance ends the chain. Only one chain can run for a caster at a time.

## Price a Weave

R means Resonance. Pay for the original bolt normally. Each echo that fires pays its seal’s normal cost and the weaving fee. The peak estimate uses the most expensive path at full charge, before gear, skill and casting modifiers. Preview and appraisal spend no Resonance.

The fee starts at 4 R. Each additional strand multiplies it by about 1.68. Each additional potential echo multiplies it by about 1.41. Restrictive wards are free. The fee doubles for every 50 combined base Resonance above 50 and for every four additional native circles. For a Circle 1 bolt and seal costing 50 R together, one, two and three echoes on a single strand cost an extra 4, 6 and 8 R per echo respectively.

## Server Rules and Verification

The server obtains the held book, known glyphs, spell tiers, circle and fees itself. It uses the existing Jev service when configured through the world key interface or TYPESAFE_API_KEY. An appraisal sends registry IDs and bounded mechanics, never spell names, world data or player identifiers. Jev can adjust the calculated fee by one R in either direction. The local fee applies if the key is missing, the request times out, the budget runs out or the reply is invalid. A quote lasts one minute at 20 ticks per second. Binding stores the adjustment. Casting makes no remote calls.

The fee is the ceiling of four times two raised to the sum of the following terms, with the exponent limited to sixteen before rounding. Apply the appraisal last.

- 0.75 for each additional strand
- 0.5 for each additional potential echo on this strand
- The positive excess of bolt plus seal base cost above 50, divided by 50
- The higher native circle of bolt and seal minus one, divided by four

### Offline Checks

Run `python3 -B tools/progression/test_spellforge_routes.py --filters` from the repository root with the matching content index. Check four ingredient routes, the supply tags, both starter examples, the Resonance Pool and Ara Vitae recipes, and the book and glyph inputs. The list gives one valid set of inputs per Filter glyph. To make a Filter, place wool between two iron nuggets in a row. It does not record a server pass.

The [historical scribing log](glyph-scribing.txt) predates the Filter change. Twelve entries used Attribute Filter. Keep the original results intact. For a new server run, follow [Scribing by Act](spellbuilding-checks.md#scribing-by-act) and pass the new log to `test_glyph_routes.py --log`. Include actual gathering and selection through the book in the separate Survival review.

### Matched Client and Server

Start with the two examples above in Survival. Record supplies and Resonance before and after binding, a matching cast and a miss. Try a named ingredient and a missing ingredient. Swap the bill after appraisal. Verify that a refusal takes nothing. Reorder the same settings, replace one vessel, then unbind. Check the exact debit each time and that the original pages survive.

Repeat the starter monster test using [Dragonfly](spell-flights.md#modifier-order-and-limits) as the saved source. Check a plain bolt and a cosmetic-only variant as controls. With local appraisal and no discounts, compare the preview, maximum and actual debit. The flight surcharge belongs to the bolt once. Use the native costs for the weaving fee.

| Source | Circle | No Match | One Matching Echo | Peak |
| --- | ---: | ---: | ---: | ---: |
| Plain or cosmetic bolt | 1 | 25 | 25 + 20 + 4 = 49 | 49 |
| Dragonfly | 3 | 74 | 74 + 20 + 4 = 98 | 98 |

Change only the saved flight after appraisal and check that the old quote cannot bind. Switch to an identical glyph sequence on another page without the saved flight. Check the plain price. Return to Dragonfly and verify the higher circle. Empty the bar below the follow-up cost and check that no free echo fires. Check for a single chain when several projectiles connect.

Run WeaveTest for the curve, malformed patterns, conditional paths and fallback answers. On matching clients and servers, check no-key play, a configured appraisal, two players with different books, an altered slot after quoting, a cancelled cast and a logout during the second echo. Verify reloading the book restores its threads and stored rain. A disabled Ars installation should load without the forge.
