Start with the [[guide-spellbuilding|eleven-Rune wheat harvester]]. Give the circuit enough stored Resonance to wake every step. The jar keeps it working between deliveries. A second, isolated reserve can keep the flower beds alive through an outage.

## Connect a Power Source

1. Give **Hydroangeas** a supply of water. Bind the flowers to a **Resonance Spreader** and aim it at a **Resonance Pool**. Keep water flowing to each bed.
2. Put a **Create Fluid Pipe** against the pool. Turn a **Mechanical Pump** with a **Water Wheel**. Point the pump toward the destination. Use a separate stream for the wheel so it can still turn during a shortage at the beds.
3. Feed a **Resonance Jar** touching an inscribed Rune. Use a **Conduit Binder** on that Rune to share the inlet. Or pump Liquid Resonance straight into the Rune. The Rune takes what it needs and keeps the charge for its own work.
4. Watch the jar, the Rune’s charge and the Count after the spell. Cut the supply and let the reserves drain. A ripe crop stays put through a scan when the circuit is dormant. Reconnect the supply and let the clock send the next scan. Leave the parchment in place.

**One Resonance** is **1 mB** of Liquid Resonance, **100 Botania mana**, **1 Ars Source** or **1 LP**. Moving it between tanks does not produce more. A binder reaches at most 32 loaded, inscribed Runes, counting the inlet. Different owners and gaps stop it. Each stone inlet accepts up to 20 per second. Large networks need more than one inlet.

### Set the Supply Order

Place a **Resonance Distributor** between your sources and the service jar. Use a **compass** on a face to cycle its role. Use an **empty hand** to see the roles, stored liquid and totals. The owner can change an empty port. Let a filled port finish sending its liquid before switching it. An external signal pauses distribution.

| Face | Starting Role | Example |
| --- | --- | --- |
| Top and north | Renewable | Pump the pool into one of these faces. |
| West | Reserve | Put a separately filled tank against this face. |
| East | Emergency | Put a supplied Blood Altar against this face. |
| Bottom | Primary Output | The service jar feeding the farm. |
| South | Closed | Choose Secondary Output to feed a lower-priority jar. |

Use separate connections. **Only Renewable accepts pushed liquid.** Put a drainable source directly against Reserve or Emergency. Avoid connecting the same tank on two faces or routing an output back into the input. The primary destination gets first choice. Within a priority the distributor rotates through available faces.

The distributor moves up to **20 mB every 0.25 s**. Each input can hold 120 mB. Renewable power fills available space. A lower priority waits for 4 s without the preferred supply and for its destination to reach 12 mB or less. It refills toward 36 mB. The next available renewable delivery takes priority again. Leave enough in the service jar to cover the wait.

For a **Blood Magic** backup, use the **Neo Vitae Ara Vitae** Blood Altar in Act 5. Supply real LP from health or mob offerings. Let the flower water run out while the wheel keeps turning. The reserve should fall first. Watch the Emergency total and the altar level together. Restore water, let the pool refill and check that the altar stops draining.

### Choose a Generator

In Act 3, try **Hydroangeas** with water, **Endoflame** with fuel, **Munchdew** with leaves or **Gourmaryllis** with food. Other sources include Resonance Berries in a heated mixer, refined Resonium and the Experience Lantern. **Thermalily** uses lava in Act 4. Keep food, leaves, heat, fuel and water in the budget. A water wheel supplies rotation. A fan still needs the right processing block.

For the following machines, check the act and Arcana together. Use the input on the machine and drain its tank with a pipe or distributor. Each generator stores up to **450 R**. Unused processing allowance waits in the machine. A full tank stops production.

| Machine | Act · Arcana | Input and Conditions | Output |
| --- | --- | --- | --- |
| Resonance Distributor | 3 · 15 | Compass on a face | Routes existing liquid |
| Resonance Solar Collector | 4 · 20 | Glass, clear daylight and unobstructed sky | 1 R per 2 s, up to 300 per glass |
| Lunar Well | 4 · 20 | Amethyst shard and open night sky | 0 at new moon to 4 R per 4 s at full moon, up to 240 |
| Resonance Lightning Rod | 5 · 25 | Copper ingot, a lightning rod directly above and an actual storm strike | 240 R in one burst with room for all 240 |
| Soul Furnace | 5 · 25 | Soul Phial with a captured soul from Soul Stitch | 4 R per second up to 40, keeps the phial |
| Resonance Reclaimer | 5 · 30 | One piece of enchanted equipment | 12 R per non-curse level, up to 96 |
| Geothermal Crucible | 6 · 35 | Use the forged Cauldron in the recipe. Supply a water bucket over a natural geothermal vent. | 1 R per second up to 100, returns the bucket |
| Leyline Tap | 6 · 35 | Amethyst shard, with budding amethyst directly beneath | 1 R per 2 s up to 120 |

**Reclaiming destroys the item.** Read the offer first. To accept, use the same unchanged piece on a **different face** of that machine after 0.25 s and within 6 s. Walk away to keep it. Equipment with an inventory or loaded ammunition cannot be reclaimed.

## Read a Runic Circle

Set every Rune on a full, dry support. The whole floor under the design, including the inside, links, rim and crossings, needs full blocks and air immediately above. Keep crops, slabs, pipes and water outside the drawing. The two continuous strokes of a circle stay visible across its links. Only the arrows carry events.

| Layer | Where to Build It | How It Counts |
| --- | --- | --- |
| Rune | Directly under the glyph | One material for this Rune. |
| Connection | Under the straight run of Relays between two glyphs | Every intervening support must have the same affinity. The two endpoint materials are independent. |
| Circle | Along the whole closed rim, counting both strokes | Use the exposed floor. Where the rim meets a Rune, put the rim inlay **one block below its support**. Count each rim position once. |

**Try Gold → Copper → Lapis.** Put gold under one glyph and lapis under the next. Set a straight Relay between them on copper. The connection gets the copper speed benefit. Two copper glyphs with a stone Relay between them have a plain connection. Directly adjacent glyphs have no room for a separate link material. A straight connecting Relay uses its support for the path. A turn begins a new path.

At **50%** matching rim blocks, the circle gives half strength. At **75%** it gives three quarters. At **100%** it gives full strength. Below half the circle carries signals without an attunement. At an exact tie between two bonus materials, the earlier one in the table wins. A Rune takes at most two different surrounding bonuses. A repeated affinity uses its strongest circle once. Two matching approaches do not double a single connection benefit.

### Choose the Floor

The table gives full-strength circle effects. Use full blocks. The alternatives in the same row share an affinity. Copper and Cobalt can share a speed path. Gold and Brass alone can fill a Conservation rim.

| Affinity and Alternatives | Under a Rune | Along a Connection | Around a Circle |
| --- | --- | --- | --- |
| Stone and ordinary full blocks | Normal operation | Normal passage | Normal operation |
| Blackstone, Polished Blackstone or Livingrock | 15% less upkeep | 10% less upkeep | Permanence saves 20% upkeep |
| Copper or Cobalt | 0.1 s shorter step | 0.05 s shorter step along that exit | Haste shortens steps by 20% |
| Iron or Andesite Alloy | 4 extra waiting events | 2 extra on that input | Equilibrium adds 4 |
| Gold or Brass | 10% cheaper activations | 5% cheaper activations | Conservation saves 15% |
| Lapis Lazuli or Fluix | 25% more sensing range | 25% more sensing range | Insight adds 25% |
| Amethyst, Manasteel or Resonance Gem | 4 more R per second at the inlet | 4 more R per second | Harmony adds 8 R per second |
| Emerald or Livingwood | 20% cheaper tending | 10% cheaper tending | Abundance advances a replanted crop after a harvest |

Use solid copper blocks at any weathering stage, with or without wax. Sensing stops at 16 m. The 5 m limit on a Harvest cast still applies. Faster steps take at least 0.15 s. Tending includes farming and pure restorative spells. Abundance gives a chance at an extra growth step, in proportion to circle strength. A cost rounds up to a whole point and stays positive. Upkeep carries fractions forward. Crouch and read the owner’s inspection to check the result. The material stays with the floor when you take a spell elsewhere.

## Mark Beds and Machines

Use a **feather** on your inscribed Rune. Then use it on each site. Touch the same site again to remove it. Use the feather on the same Rune to finish. A selection expires after 2 minutes without a mark. Stand close enough to touch each site. A Rune remembers up to 64 sites within 24 m. Stay in the dimension, keep the sites loaded and keep permission to work there.

| Instruction | Insert | Mark With the Feather |
| --- | --- | --- |
| Match | Flint | The exact blocks and states to require. Every marked block must still match. |
| Place | Flower pot | A supply barrel and the plants to replace. Mark a living Hydroangeas already bound to its spreader. |
| Nursery | Bowl | A barrel, Petal Apothecary, composter and soil for blue and cyan flowers. Hold the corresponding petal in your off hand when marking soil. |
| Feed | Carrot | One Gourmaryllis, the carrot barrel first and the baked potato barrel second. |
| Harvest a Plot | Touch → Harvest → Area of Effect → Area of Effect | The planted center of each separate 3×3 plot. |

A successful Place, Nursery or Feed action costs **1 R** in addition to listening. Signal Place or Nursery to take one step. Feed waits on its own flower. To mark a vacant bed for an ordinary plant, hold the plant in your off hand and touch the top of the ground. Place only uses stock at the marked beds.

### Keep Hydroangeas Growing

1. Start with blue and cyan mystical petals, bone meal, wheat seeds, water buckets and space in the Nursery barrel. Grow one of each color on the marked soil. The Nursery plants a petal, applies bone meal and turns a tall flower into four petals. Keep one petal of each color for planting.
2. Route wheat and excess seeds to compost. Return the bone meal to stock. Refill the empty buckets and return them. Protect the wheat seed supply for brewing.
3. The Nursery fills the Petal Apothecary, adds **two blue and two cyan petals**, then one wheat seed. It collects the Hydroangeas and stops brewing at eight in stock. Keep unrelated ingredients out of the bowl.
4. Mark the same supply barrel for Place. Stagger planting. Keep each healthy flower bound and record its bed before it decays. When the bed is vacant or a dead bush remains, Place draws one real flower and restores its connection. Leave at least 10 s between Hydroangeas replacements on one Rune.
5. Feed both service Runes from a separate reserve. Keep that reserve, the petal beds and the water input working through the farm’s outage. A pile of flowers alone cannot restart a dry system.

### Size a Flower Nursery

For 48 staggered Hydroangeas, start a new bed every 75 s. Use a separate reserve of 600 R for the Nursery and Place Runes. Keep their supply isolated from the main field. Reserve **48 wheat seeds per hour** for brewing before you compost spare seeds. Keep replanting stock separate.

Each tall flower yields four petals and costs one to plant. A batch of 32 blue and 32 cyan tall flowers needs **64 bone meal** and leaves 96 petals of each color for brewing. Feed wheat and spare seeds to separate composters. Use hoppers to return the bone meal to the Nursery barrel. A wheat harvest alone can leave the beds short.

Start with twenty groups of four watered 4×4 wheat beds on Rich Soil. Give them season glass, light, room to grow and a separate mechanical harvest every 60 s. Keep 192 bone meal and 128 loose wheat seeds available at startup. Outside the crop’s preferred climate, allow twice the growing space and start with 256 bone meal. Check the stock after several harvests. If it falls, restore growing conditions or reduce the number of beds in service. The flowers also need fresh water. Watch the supply at each bed.

### Feed Three Gourmaryllis

Give each flower its own Feed Rune, feeding space and clear route through a spreader to a pool. Keep other food and collectors out of the pickup area. Each flower alternates **one carrot** and **one baked potato**. The next turn depends on actual acceptance and digestion. If a barrel empties, refill that barrel. If a pool fills, restore the outlet. Inspect deliveries and meals separately.

Use **Touch → Harvest → Area of Effect ×2** for a 3×3 plot. Its base price is 85 R at Circle 4. Aim through open space within 5 m of each marked center. Plant one kind per plot. All nine plants must be ripe and clear above. Leave room in the collection chest. A Rune serving several plots moves on after a successful cast.

Sort carrots directly into their barrels. Process potatoes with a waterwheel-driven **Encased Fan** blowing across a sheltered fire onto the cooking line. Keep uncooked potatoes off the serving belt. Track the food, drops, cooking backlog and stored Resonance from one full crop cycle to the same point in another. An opening reserve can hide a deficit. Count every active Relay and control as well as the spells and meals.

### Harvest an 18×18 Field When Ripe

1. Divide the field into **36 plots** of 3×3. Alternate carrots and potatoes like a checkerboard. Keep each plot flat. Step the six strips down one block at a time toward the middle, then back up. Keep the middle two strips level. Water the Rich Soil, protect it with greenhouse glass and leave the crop heads clear. Keep plant light at 9 or more and sky light at 10 or more.
2. Split each strip into two banks of three plots. Set a **Harvest** Rune over the middle plot of each bank, 4 m above the soil and 1 m **away from the middle seam** of the field. Leave an air gap between neighboring banks. A shared Rune face lets a binder feed both sides. Give it polished blackstone support and clear sight of all three centers. Use a feather on the Rune, mark each planted center and use the feather on the Rune again. Select **Ripe** with a Harvest glyph or organic compost. For the three northern strips put **Gather** 1 m west of Harvest, on lapis. Aim Harvest west and Gather north. Place a chest 1 m north and 1 m up from Gather. Turn the arrangement halfway around for the three southern strips. Give Gather the binder. That makes 12 Harvest and 12 Gather Runes.
3. Give each Gourmaryllis its own **Feed → Relay → Fork** circle. Aim one branch at **Count** to tally deliveries and the other at **Store** to record the barrel alarm. Use polished blackstone for the rim, supports and link. Put the supply distributor under the Fork and attach the binder to the Fork. Keep all three circles clear. These fifteen Runes bring the total to **39**.
4. Pair two [[guide-signal-wiring|Signal Links]] for each circle. Choose a different pair of items for each circle so its alarm stays separate. Run Signal Wire from the barrel alarm to the transmitter. Mount the receiver on the side of the polished blackstone block directly under Store. When either barrel empties, keep the signal on until both barrels refill. Store reads the alarm on each delivery.
5. Leave each field distributor open between its jar and Gather. Remove the field timer and the twelve receivers that closed the supplies. Keep the kitchen controls. Harvest and its dedicated Gather sleep while every plot is growing. They keep stored charge and partial upkeep. When a plot’s ninth plant ripens the bank draws power, checks the path and casts once. Gather stays awake until its deliveries finish. An extra input from an ordinary circuit keeps Gather listening.
6. Sort food into separate stores. Send potatoes through the smoking line in stacks of up to 16. Stage exactly **32 carrots and 32 baked potatoes** at a time per flower. Fit a Threshold Switch to each barrel. Power each switch with an adjacent energy store or charged cell. Open that circle’s supply when both are full to 32. Keep the refill belts stopped during service. Extend power for **5 s** after the first barrel empties. Let the last meal finish, check the Count and refill only when both barrels are empty.
7. Keep a restart reserve separate from output. All 36 plots at once cost **3,060 R** for the harvests alone. Leave room for upkeep, food deliveries and supply lines. Compare charge, crops and stock at two quiet points after full deliveries. Inspect each Rune with an empty hand to read its listening time, debit and work. If storage falls, check for an extra input to Gather, a blocked chest or a crop shortage.

**Check the First Plot.** While eight plants are ripe and the ninth is still growing, both Runes can stay dark beside a full jar. When the last crop ripens, watch the Harvest mark flare and the drops move into the chest. If the chest is full, the power runs out or the owner leaves, the Rune waits. It retries when the problem clears. The inscription stays in place. If another plot is ripe, the Rune takes its next turn after the cooldown. For a timed field, select **Timer** and connect a supply clock.
