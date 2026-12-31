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
| 6 | When | One unit | Select this mode on Branch. Play the next unit on a match or skip it for free. |
| 6 | Seek | One unit | Casts from the nearest match within 16 blocks. No match means no spell. |
| 7 | Repeat | One unit | Plays once, then checks every half second. Stops on a failed test, a failed cast or its limit of two to five plays. |
| 8 | Echo / Last Echo | No extra unit | Copies the first or last spell in this cycle’s order. |
| 9 | Divide | One unit | Plays it three times at one third damage each. Budget for three casts. |

## Try Three Combinations

| Build | Lay These Cards in Order | What to Watch |
| --- | --- | --- |
| Delayed second shot | Timer → Harm Bolt → Harm Bolt | The second bolt starts out in front of you. A failed first cast cannot start the timer. |
| Wide pair | Fan → [[exile_core:deck_card|Twin Cast]] → Harm Bolt → Harm Bolt | Use a Starglass staff for the four slots. Two bolts leave on different headings. Put Fan before the group. |
| Conditional pair | Branch set to Foe → Harm Bolt → a parchment with Projectile → Conjure Magelight | Aim at a hostile creature for Harm. Aim at a wall to leave a light. Check that both parchments fit the focus. |

For the [[guide-spellbuilding|circle check]], take the highest spell circle in the draw, including both sides of a Branch. Add one per [[exile_core:deck_card|Twin Cast]], Triple Cast, Trigger, Timer, Expiry, Branch, When, Seek or Repeat. Repeat also adds one for each play above two. Fan, Echo, Last Echo and Divide add none. A plain Harm Bolt is circle 1. A [[exile_core:deck_card|Twin Cast]] pair is circle 2, and adding Fan leaves it at 2.

## Set a Logic Card

Start with a **Branch** card and a parchment holding **Touch → Harvest → Item Pickup**. Branch and Seek can go on a vessel in Act 6. Repeat opens in Act 7. Look for logic cards in boss loot.

1. Stand within four blocks of an **Arcana Bench**. Hold Branch and **use it in the air**. Keep the crosshair off the bench.
2. Choose **When**, leave **Is** selected and pick **Ripe Crop** in the Block column. Selecting the test writes every card in the held stack. Split off one first if you want different settings. **Escape** cancels. With a keyboard, move with Tab or the arrow keys and choose with Enter or Space.
3. Lay **When Ripe Crop** first on a Starglass wand. Put the parchment after it. That fills two slots. All three glyphs on the parchment share the second slot.
4. Stand close to full-grown wheat and use the wand. The crop replants, the wheat goes into your pack and the cast costs 25 base Resonance. Try the same wand on the new shoot. The deck advances without using Resonance or a scroll charge.

**Keep the bench shortcuts.** Use a card on a clear part of the bench to cycle tests. Sneak-use flips the test on Branch, When and Seek. On Repeat it cycles from two to five total plays, then the same counts inverted. Aim at a vessel on the bench to add the card to its deck.

### Choose What to Test

| Column | Tests | What Counts |
| --- | --- | --- |
| Creature | Foe, Ally, Player | A hostile mob or a mob targeting you is a foe. The last player who hurt you can count too. Allies include teammates and creatures you own. |
| Creature | Animal, Undead, Arthropod | A sheep is an animal, a zombie is undead and a spider is an arthropod. An animal can also be an ally or foe. |
| Creature | Wounded, Stained | Wounded means **below** half health. Exactly half counts as **Is Not Wounded**. Stained accepts any of the eight stains. |
| Stain | Wet, Oiled, Chilled, Burning | Check one condition even if others are present. Chilled reads the freeze meter. Burning reads fire on the creature. |
| Stain | Shocked, Bloody, Hallowed, Cursed | Each reads its own stain. A creature can be Bloody without being Wounded. |
| Block | Ore, Log, Ripe Crop, Growing Crop | The ore and log tags include more than one material. A growing crop still has a growth stage left. Ripe Crop means the final stage. |
| Block | Liquid, Water, Lava, Powered | Liquid includes blocks holding fluid. Water includes waterlogged blocks. Powered reads an on/off property or a positive power level on the block itself. |

**Is Not** reverses the test within its target group. An empty space never passes. Creature and stain tests need a living target. Block tests need a block recognized by one of the block tests. **Is Not Ripe Crop** includes a log. Choose **Growing Crop** to target young plants. **Is Not Powered** specifically needs an off switch or a zero power level. A stone beside a lever does not qualify.

**Aim and reach.** Branch, When and Repeat read your crosshair out to 32 blocks or use the target an earlier card reached. A direct Touch still needs a target in reach. Seek searches within 16 blocks of the cast point, skips the caster and aims the next unit at the closest match. A nearer target can be behind you. **Seek Foe → When Wet** checks the nearest foe once. If it is dry, the wand stops there even when another foe is wet.

### Build a Working Deck

Each **→** separates physical cards. The words inside **[brackets]** go together on one parchment, in the order shown. Start with a Starglass focus, a wooden shaft and a string binding. Use the listed focus if a spell needs another school. Costs are base Resonance per successful play. The circle covers the whole draw.

| Goal | Cards in Order | Circle · Cost | What to Look For |
| --- | --- | --- | --- |
| Harvest at a distance | Seek Ripe Crop → [Touch + Harvest + Item Pickup] | 2 · 25 | Collect the nearest mature wheat even when a seedling is under the crosshair. |
| Switch on a lever | When Not Powered → [Touch + Interact] | 2 · 15 | Aim at the lever. One cast turns it on. A second leaves it on and costs nothing. |
| Shear a sheep | Seek Animal → [Touch + Cut] | 2 · 5 | Make a woolly sheep the nearest animal. Other animals also match, so check the pen first. |
| Gather timber | When Log → [Touch + Break + Item Pickup] | 2 · 25 | Break an oak log and collect it. A plank fails the test. |
| Mark a path | When Log → [Touch + Conjure Magelight] | 2 · 30 | Aim at a clear face of a log. Leave a light on the face. |
| Drain a pool | Seek Water → [Touch + Evaporate] | 2 · 55 | Start with an isolated source. Nearby water can flow back in. |
| Freeze a crossing | Seek Water → [Touch + Freeze] | 2 · 20 | Use an Ice-tuned focus. Try a still water source with open air above it. |
| Cross water | When Water → [Self + Leap + Slowfall] | 4 · 65 | Aim across a shallow pool at the water. You leap in the direction you face and gain Slow Falling. A stone path skips the leap. |
| Lift a curse | When Cursed → [Touch + Dispel] | 2 · 35 | Use a Holy-tuned focus. Aim at a cursed creature in reach. Dispel can clear other effects as well. |
| Strike a wet foe | Seek Foe → When Wet → [Touch + Harm] | 3 · 20 | All three slots fit on one Starglass wand. A dry first match takes no damage. |
| Tend a field | Branch Ripe Crop → [Touch + Harvest] → When Growing Crop → [Touch + Grow] | 5 · 15 or 75 | Use a Nature-tuned Starglass **staff**. Harvest ripe wheat, grow young wheat and skip other targets. |
| Stop after the harvest | When Ripe Crop → Repeat Ripe Crop 3× → [Touch + Harvest + Item Pickup] | 4 · 25 per play | Keep pointing at the replanted wheat. It fails the next check, so the three-play limit costs only one harvest. |

**Tune a focus before cutting it.** Use the leaching tub in a Chemist’s Lab with a Starglass Shard, vinegar and a silver nugget or silver dust for Ice. For Nature, use potassium carbonate dust or potassium nitrate dust in place of the silver. For Holy, use Sea Salt. Cut the tuned shard into a focus. Keep **Unstable** parts out of a deck that depends on order. Untuned Shardglass supports both schools but shuffles.

**Read the two arms.** In the field deck, the first unit after Branch is the Harvest parchment. The second is **When Growing Crop** together with the Grow parchment. Both arms count toward the circle. Only the one that plays costs Resonance. Grow and Slowfall need a Mage’s Spell Book. A circle 5 cast is within the normal limit at Channeling 49.

**Guard the first play.** Repeat always tries once before it checks. Choose a total of two to five plays. Every ten ticks it tests again. Put When before Repeat if even the first play must pass. A failed test stops the run. A successful play can change the very thing the next test reads.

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
| The deck advances without a spell | Check your Resonance and the scroll’s charges. Look for an incomplete group, a When whose test failed or a Seek without a target. |
| A staff does nothing | Empty the other hand, check durability and release Use. Wait for recharge if you just emptied the deck. |
| The wrong spell goes next | Read the arrow and check for Unstable. Editing restarts the draw. A group can wrap once to the beginning. |

Return to [[guide-spellbuilding|Spellbuilding]] for the book editor, glyph prices, parchment recipe and circle table.
