For your first deck, use **one Starglass wand and one Harm Bolt parchment**. Fire once before adding more cards. When the bolt works, add a second copy and try both orders below. You can see exactly what [[exile_core:deck_card|Twin Cast]] changes.

| Cards in Order | First Use | Second Use |
| --- | --- | --- |
| Harm Bolt → Harm Bolt | One bolt. The next card is ready after the shaft delay. | One bolt, then the deck recharges. |
| [[exile_core:deck_card|Twin Cast]] → Harm Bolt → Harm Bolt | Two bolts together, then the deck recharges. | Once recharged, both fire again. |

Each **Harm Bolt** is one [[guide-spellbuilding|Spell Parchment written with Projectile → Harm]]. The two glyphs fit on one card. Two bolts need two written parchments in these examples. Budget **25 Resonance per bolt**, or **50 for the pair**, before modifiers.

## Cut and Assemble a Wand

Find [[exile_core:starglass_shard|Starglass]] in the core of a Starfall crater. Keep the shard whole. You also need one stick, one string, a loose rock and a knife.

1. **Focus Crystal.** Sneak-use the shard on top of a solid block. Cycle the untouched pattern to Focus Crystal. Chip away the marked cells with the rock.
2. **Wand Shaft.** Start with the stick on a clear surface the same way. Choose Wand Shaft and cut away the excess with the knife.
3. **Wand Binding.** Start with string, choose Wand Binding and trim it with the knife. An ordinary tool binding will not fit.
4. **Assembly.** Sneak-use the first part on a [[crafting stump]]. Add the other two. Use an empty hand to cycle the ghost between **Wand** and **Staff**. When it shows the tool you want, [[guide-knapping|seat the joint]] with a loose rock or hammer. To recover the loose parts before finishing, sneak-use the stump with an empty hand.

{{wand-parts}}

The **crystal** sets capacity, draw and schools. The **shaft** sets the wait between casts and how far they can stray from your aim. The **binding** sets the recharge after the last cast and how much Resonance the spells use. Waiting for a recharge resets the deck. It does not restore a scroll’s charges.

## Load and Edit Cards Safely

**Take a card off with an empty hand.** Sneak-using a wand or staff you are **holding** on the Arcana Bench can destroy it to teach you its spells.

| Goal | On an [[Arcana Bench]] | In Your Inventory Near the Bench |
| --- | --- | --- |
| Start | Stand upright and use the wand or staff on a free cell. | Stand within four blocks of the bench and open your inventory. |
| Append one card | Use the card on the cell holding the vessel. | Pick up the card and right-click the vessel. |
| Undo the last addition | With an empty hand, sneak-use that cell. | With an empty cursor, right-click the vessel. |
| Take the loaded vessel | Stand upright and use an empty hand on the cell. | Pick it up normally. |

Editing restarts the deck at the top. To change the first card, take the later cards off in reverse order and lay them back after the change. Hover over the vessel to see its draw, allowed schools and stored scroll charges. The **▶** marks the next draw. An **Unstable** vessel shuffles its order each cycle. Removing a card always takes the last one you laid.

## Choose the Focus

Every school on a spell must fit the crystal. Look up individual words in [[guide-glyph-recipes|Glyph Recipes]]. A Starglass focus accepts Evocation and Lightning, so **Harm Bolt** fits and a Firebolt scroll does not. Schoolless words and deck controls can go on either focus. A crystal cut from a shard tuned in a Shard Bath uses its tuned school. The table shows untuned values.

{{focus-crystals}}

A staff doubles the listed slots and takes half as long again between casts. It draws the same number of units. With the Starglass parts above, that gives **three slots on a wand or six on a staff**, with a draw of one.

## Read a Deck From Left to Right

A **unit** is one spell, or a control card together with everything it needs. **Draw** tells you how many units start on one use. A draw of one can still fire several spells. A control that runs out of cards can reach back to the start once. Put the complete group together to keep the order predictable.

The town **Scribe** sells a changing selection of deck cards. Bosses can drop more cards, including the logic cards. The act shown is the earliest you can lay each kind on a vessel.

| Act | Card | What Follows It | What You Get |
| --- | --- | --- | --- |
| 3 | [[exile_core:deck_card|Twin Cast]] | Two units | Both go off together. |
| 3 | Trigger | Carrier, then follow-up | The second fires at the first impact. A missed shot does not set it off. |
| 3 | Timer | Carrier, then follow-up | The second fires along the first spell’s path after 10 ticks, or sooner if its projectile ends. |
| 5 | Triple Cast | Three units | All three go off together. |
| 5 | Fan | One group | Spreads a group over a 30° arc. One bolt alone stays centered. |
| 5 | Expiry | Carrier, then follow-up | The second fires where the carrier ends. |
| 6 | Branch | Yes unit, then no unit | Plays the first if the test passes, otherwise the second. Only the chosen side pays. |
| 6 | Seek | One unit | Casts from the nearest matching target within the search area, up to 16 blocks each way. No match means no spell. |
| 7 | Repeat | One unit | Plays once, then checks every half second. Stops on a failed test, a failed cast or its limit of two to five plays. |
| 8 | Echo / Last Echo | No extra unit | Copies the first or last spell in this cycle’s order. |
| 9 | Divide | One unit | Plays it three times at one third damage each. Budget for three casts. |

## Try Three Combinations

| Build | Lay These Cards in Order | What to Watch |
| --- | --- | --- |
| Delayed second shot | Timer → Harm Bolt → Harm Bolt | The second bolt starts out in front of you. A failed first cast cannot start the timer. |
| Wide pair | Fan → [[exile_core:deck_card|Twin Cast]] → Harm Bolt → Harm Bolt | Use a Starglass staff for the four slots. Two bolts leave on different headings. Put Fan before the group. |
| Conditional pair | Branch set to Foe → Harm Bolt → a parchment with Projectile → Conjure Magelight | Aim at a hostile creature for Harm. Aim at a wall to leave a light. Check that both parchments fit the focus. |

For the [[guide-spellbuilding|circle check]], take the highest spell circle in the draw, including both sides of a Branch. Add one per [[exile_core:deck_card|Twin Cast]], Triple Cast, Trigger, Timer, Expiry, Branch, Seek or Repeat. Repeat also adds one for each play above two. Fan, Echo, Last Echo and Divide add none. A plain Harm Bolt is circle 1. A [[exile_core:deck_card|Twin Cast]] pair is circle 2, and adding Fan leaves it at 2.

## Set a Logic Card

Hold a Branch, Seek or Repeat card. Use it on a **clear part of the Arcana Bench** to cycle its test. Aim at a wand on the bench and the card goes into the deck instead.

- **Use** cycles through Foe, Ally, Player, Undead, Arthropod, Wounded, Stained, Ore, Log, Ripe Crop and Liquid. Wounded means below half health.
- **Sneak-use** inverts a Branch or Seek test. For Repeat it cycles through two, three, four and five plays, then the same counts inverted. Read the card before laying it.
- **Branch and Repeat** check what you are aiming at, out to 32 blocks, or what an earlier spell hit. For a creature test, even an inverted one needs a creature. **Seek** searches nearby instead.

## Pay for Casts and Restore Charges

Parchments and scrolls draw on the same **Resonance** bar. Each successful play costs Resonance, including a repeat. A scroll for a spell you have not learned also spends one stored charge the first time it succeeds in that draw. Two separate scrolls pay separately. An Echo, Divide or Repeat using the same card shares its charge. A refused cast, unused branch or missed Seek leaves that card’s charges alone.

| If You Want To | What to Do |
| --- | --- |
| Refill a scroll | Remove it from the vessel. Use it on a tank or jar holding enough Liquid Resonance to fill it completely. |
| Work out the amount | A fresh scroll holds 11 minus its circle in charges. Each missing charge costs 25 mB × its circle. A circle 3 scroll at 5/8 needs 225 mB. |
| Learn one named spell | Sneak-use the **loose scroll** on the Arcana Bench. This consumes the scroll. Later copies keep their charges for you, and reading one by hand leaves it intact. |
| Learn the spells in a spare vessel | Sneak-use the **held wand or staff** on the bench. If it teaches you anything, you lose the vessel and the cards that taught you. Other cards come back. If nothing new is in reach, the vessel stays intact. |

Stored charges stay on the scroll even after you learn the spell. Learning is personal. A scroll another player can reuse may still cost you charges. You still need enough Resonance and the right circle to cast from a vessel.

## Charge a Staff

Empty your other hand. Hold Use and release. A tap casts normally. From **Channeling 45**, a full second of charge adds one free level of power. At **65** you can charge for two levels, and at **85** for three. Heavy plate can slow the charge. The spell itself still costs Resonance.

## Diagnose a Silent Deck

| Symptom | What to Try |
| --- | --- |
| The card stays in your hand | Check capacity, every school on the spell and the card’s act. In the inventory, move closer to the bench. |
| The arrow stays on the same group | Check the combined circle. Try a spell by itself or take a control card out. |
| The deck advances without a spell | Check your Resonance and the scroll’s charges. Look for a control without a spell or a Seek without a target. |
| A staff does nothing | Empty the other hand, check durability and release Use. Wait for recharge if you just emptied the deck. |
| The wrong spell goes next | Read the arrow and check for Unstable. Editing restarts the draw. A group can wrap once to the beginning. |

Return to [[guide-spellbuilding|Spellbuilding]] for the book editor, glyph prices, parchment recipe and circle table.
