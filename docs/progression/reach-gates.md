# The Reach gates: what each one tests

The four Reach gates (Act 10, `exile_frontier:reach_gates`) are the mega multiblocks of #461 to #464, with Pyrrhium's
coils in #448. This page is what each gate **tests**: the quantity delivered into it, how much opens its Reach, and
three example roads that deliver it (#1131). It follows the many-roads principle in `README.md` § Principles: test
the condition, not the key. A gate measures a quantity through one of Exile Core's shared measures. Anything that
delivers the quantity counts, including sources nobody planned. The roads below are examples, not the only answers.
They are also listed in `problems.json`, problem `reach-gates`.

What each gate is (its shell, its CelesTech frame, its lasting job, how it opens its Reach) stays in its own issue.
Only the test is decided here.

## Shared rules

- **A gate tests a quantity, never a source.** Its input ports (#449) take the quantity from any block that supplies
  it. A gate never checks which mod or machine is on the other side.
- **Thresholds are measured in the pack's own units** (#35, `EnergyUnits`: 1 FE = 100 J, 1 FE/t = 2 kW, 1 su = 10 W)
  and the one heat ladder (`HeatLevel`). The Flywheel and the Tower both hold about 1.6 GJ, so neither grid has an
  easier gate.
- **A slow road is allowed, and so is a cheap one.** A weaker source fills a gate more slowly; it is never refused.
  When a road turns out too cheap, raise its honest cost (time, upkeep, risk). Don't block it with a special case.
- **The numbers are data.** Each gate reads its threshold and per-source rates from one file,
  `data/exile_frontier/exile/reach_gates/<gate>.json`, so a new source is a new row, not new code. The defaults below
  are recorded in `design-calls-sweep-1130.md`, to be tuned in play.

## The Great Flywheel (the Gearward, #461)

- **Quantity:** Create stress (su) delivered to the wheel's input shaft, built up over time as stored kinetic energy.
- **Threshold:** a full store of 1.57 GJ, which is 65,536 su for two in-game days (48,000 ticks). Bearing friction
  takes the first 4,096 su, so a smaller input never fills it. More stress fills it faster; less fills it slower.
- **Roads:**
  1. *Tech: burn fuel in engines.* Steam engines on boilers (`create:steam`) or Diesel engines
     (`createdieselgenerators:engines`) on the input shaft.
  2. *Tech: turn grid power into motion.* Crafts & Additions electric motors (`createaddition:power`) on FE from
     CelesTech's thermoelectric generators or any other FE source.
  3. *Husbandry: set draft animals walking.* A paddock of horse cranks (`createhorsepower:horse_crank`, Act 1). Each
     horse, cow or llama walks its circle. Many animals are needed, and the wheel fills over days.

  A wind or water farm on Create sails and wheels (`create:kinetics`) also counts.

## The Mega Foundry (the Kiln, #462)

- **Quantity:** heat at the foundry's hearth, read through Exile Core's `Heat` query (the one heat ladder). Each
  hearth position reads its own rung, so any block that gives heat counts. Create's blaze-burner heat level is read as
  a rung: Kindled is Hot and Seething is Blazing. That covers the blaze burner and the Sorcerer Blaze Burner alike.
- **Threshold:** every hearth position at Blazing or above, held for one in-game day (24,000 ticks) without a break.
  A break starts the day over. Starfire stays the foundry's lasting job (Act 10's alloys), not its gate.
- **Roads:**
  1. *Tech: feed caged blazes.* Create blaze burners on blaze cake under the hearth (`create:burner`).
  2. *Magic: pipe Source to the burners.* Sorcerer Blaze Burners (`createarscompact:sorcerer_burner`, Act 7) fed from
     Source jars. Four source tubes raise each one to Seething.
  3. *Tech: burn star matter.* Star matter in the foundry's fuel port (`celestech:stellar`), which holds the hearth at
     Starfire. Pyrrhium coils (#448) do the same with no fuel once Pyrrhium is found.

- **Lasting job (#462): the Starfire furnace.** After the Kiln opens, the Mega Foundry takes only Starfire-rung
  recipes (a recipe's `heat` is Starfire). It alloys the four Reach exotics into the Reach materials: Tensium to
  spring steel, Fulgurium to charged copper, Prismium to starlit crystal, and Pyrrhium to kiln glass. Star matter
  in the fuel port holds Starfire; Pyrrhium coils (#448) hold it with the port empty.
- **No second copy of a recipe.** CelesTech's stellar foundry and forge (Act 9) keep their own Act 9 recipes
  (stellar alloys from star matter, `celestech:fundicion/*`). A recipe lives in one of the two: Starfire in the Mega
  Foundry, everything below it in the stellar foundry. A pack check should fail on an output made in both.
- **Shell:** ports, coils and lining follow the shell rule (#447; roles #449, coils #448); stellar alloy is the coil
  and lining material. Size stays near 15 blocks across; check its block-entity count against #443 and #324 before
  the build. The build waits on #2286.

## The Discharge Tower (the Stormwire, #463)

- **Quantity:** energy (FE) delivered into the capacitor layers, released as one pulse.
- **Threshold:** one discharge of at least 16,384,000 FE (1.64 GJ). Each capacitor layer holds 4,096,000 FE, so four
  full layers are the smallest tower that opens the Stormwire.
- **Roads:**
  1. *Tech: wire the grid to it.* Any FE on the tower's power ports: Oritech cables, Crafts & Additions wire or the
     energy wires (`oritech:power`, `createaddition:power`). One laser's worth of power (1,024 FE/t) fills it in
     16,000 ticks.
  2. *Magic: grow Resonance and pipe it in.* Liquid Resonance from Botania mana pools, Ars Source jars or the
     mechanical grindstone, burned in Resonance Coils on the power ports (`ResonancePower`: 50 FE per mB, at most
     100 FE/t per coil). This road is slower than diesel, as magic-industry seam 2 intends.
  3. *Knowledge: catch a storm's lightning.* A crown of lightning rods on the tower's top. Each storm strike on the
     crown delivers 1,024,000 FE, so sixteen strikes fill it. Storms are Weather2's (`weather2:storms`). The forecast
     radar finds one, and Exile Core already hears its bolts (`compat/weather2`).

### The Tower's shell, layers and pulse (#463)

Designed, not built (frozen with #2286 until the Reaches are redrafted).

- **Shape (shell rule #447):** a round tower about 15 blocks across and 21 tall: a base ring of power ports, four
  capacitor layers stacked above it, a crown of rod sockets on top. Each layer is a 13-block ring-and-core made of
  stellar-alloy capacitor blocks (CelesTech's alloy, so Act 9 has a purpose). Ports have a role (#449): *power in*
  at the base, *rod in* on the crown, *pulse out* on the side that faces the Stormwire's doorway. Coils (#448) are
  not used; the tower stores, it does not heat.
- **Layers:** each full layer holds 4,096,000 FE and charges one at a time from the bottom, so a half-built tower
  stores only what its finished layers hold. Layer count is the pulse size: four layers is the smallest tower that
  opens the Stormwire. More layers store more but add nothing to the gate.
- **Charge:** from any FE source on the power ports (the three roads above). A star generator fed to the ports is
  the CelesTech frame: star-generator FE counts like any FE. The tower leaks nothing but holds nothing steadily
  either: it never feeds the FE network, and its only output is the pulse.
- **The pulse:** a control block on the crown fires it. All stored FE leaves at once as a lightning strike on the
  *pulse out* port. A discharge of at least 16,384,000 FE opens the Stormwire (the doorway is #434's entry, reusing
  the Descent's see-through doorway, #48). Most of the pulse is lost to the air, so the strike, not a cable, is the
  delivery: this is the verb the hard way. Fulgurium later carries power without that loss.
- **Lasting job:** the pulse stays useful after the Reach opens. A discharge aimed at a charge-hungry machine
  (a lightning-fed recipe, such as striking a Grounding band's target) delivers a whole stack of work in one
  strike. One tower per world is enough.
- **The Cannon does not draw from the tower.** The issue's first design had the Stellar Cannon's shot draw from the
  tower. #2490 M14 cut that: the Cannon is charged only by its four chargers (`docs/stellar-cannon.md`).
- **Check against Oritech:** Oritech's large storage and flux gate hold FE and feed the network steadily. The tower
  is the only store that releases its charge as one pulse and never feeds the network.
- **Budget:** about 15 x 15 x 21 with hollow layers is under 1,500 block entities if only the ports and one control
  block tick; check against #443 and #324 before building.
- **Tests when built:** layer count read from the shell; a half-built tower stores only its finished layers; a
  discharge below 16,384,000 FE does not open the Stormwire; the tower never outputs to a cable.

## The Prism Array (the Prism, #464)

- **Quantity:** light delivered to the focus, measured as power in FE/t-equivalent, the same scale as laser beams
  (`LaserPower`).
- **Threshold:** the Array holds a focus while light in is at least 1,024 FE/t-equivalent (2.05 MW, one fully fed
  Enderic Laser). The Prism opens once a focus has been held for a quarter day (6,000 ticks) without a break. The
  Stellar Cannon fires only while a focus is held (its lasting job).
- **Roads:**
  1. *Tech: bounce lasers into it.* Enderic Lasers (`oritech:machines`), routed by Laser Mirrors into the focus.
     The focus is a beam sink (the Oritech fork's `api/laser/BeamSinks`).
  2. *Build: aim a field of mirrors at the sun.* Each mirror of the ring with open sky gives 32 FE/t-equivalent in
     clear sun from mid-morning to mid-afternoon (ticks 3,000 to 9,000), half that in rain, and nothing in a storm or
     at night. Thirty-two mirrors hold a focus through a clear midday. The weather is Exile Core's `Sky`, driven by
     Weather2 (`weather2:storms`).
  3. *Tech: focus a far star.* A star found by CelesTech's star radar, focused while nebula gas feeds the focus
     (`celestech:stellar`). This was #464's first design, and it holds a focus day or night.
