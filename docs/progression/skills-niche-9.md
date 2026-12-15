# Niche skills: wave 9 (Resilience, affinities, footing)

Ian, 2026-12-02: "Let's add Resilience (taking damage), and then skills for each environmental affinity as well, as well
as Swimming, Jumping, Sneaking, etc.", then "Maybe skills as well for regenerating health, eating food, etc." Fourteen
new skills. Same rules and format as [wave 1](skills-niche.md).

- The affinities are the ten harms of [resistances.md](../resistances.md). Cold keeps [Shivering](skills-niche-3.md),
  which now trains on cold harm too and takes its bonus off it; the other nine are new.
- Swimming and Eating already exist. Jumping, Sneaking and Sprinting join Wayfarer's footing; Recovery joins Survivor.
- Every unlock and bonus acts (`skills/Affinities`, `skills/Hardiness`, `skills/Footing`). The perks have no verbs yet
  ([#1837](https://github.com/cybersicilian/exilecraft/issues/1837)).

**One ladder for the affinities**, so a new harm needs a row and no code (`Affinities`): 20, one hit of the harm every
ten seconds is halved; 45, allies within 4 blocks take a quarter less; 70, at under a quarter of your health it can't
hurt you for five seconds, once a minute; 99, the harm with no foe behind it can't hurt you, sickness included. The bonus
takes off up to 40% and multiplies with worn pips. Foes' fire, spells and shocks still hurt at 99, so bosses stay fair.

### Resilience

- **Line:** "New skill: Resilience. You were hit and you are still here. Noted, with some surprise."
- **Trained by:** any harm you take and live through, more for a bigger hit.
- **Unlocks:** 20 Thick Skin: a hit for less than half a heart does nothing. 45 Planted: hits knock you back half as far.
  70 Seen It Before: a foe's second hit within three seconds hurts a quarter less. 99 Unbreakable: once a day, a hit that
  would kill you leaves you at one heart.
- **Branch, Toughness:** 15 Roll With It (get hit and your next dodge costs no stamina) · 30 Callus (two hits of one kind
  in a row and the second can't poison, burn or slow you) · 50 Grit (a hit can't interrupt eating, drinking or a bandage)
  · 70 Hard Head (a blow to the head can't daze you) · 90 Still Standing (the first time a fight takes you under a quarter
  of your health, foes beside you are thrown back).
- **Bonus:** −10% harm.

### Emberskin

- **Line:** "New skill: Emberskin. You stood in a fire long enough to have an opinion about it."
- **Trained by:** fire, lava and molten metal harm you live through.
- **Unlocks:** 20 Singed: every ten seconds, one hit of fire harm is halved. 45 Windbreak: allies within 4 blocks take a
  quarter less fire harm. 70 Smoulder: at under a quarter of your health, fire can't hurt you for five seconds, once a
  minute. 99 Salamander: fire and lava in the world can't hurt you.
- **Branch, Kindling:** 15 Pat It Out (sneak and you put yourself out) · 30 Hot Hands (take a lit log or a pot off a fire
  bare-handed) · 50 Flare (a foe that hits you while you burn catches fire) · 70 Trailblazer (while you burn, embers fall
  behind you and burn whoever follows) · 90 Forged (come out of a fire alive and your next hit burns).
- **Bonus:** −40% fire harm.

### Grounding

- **Line:** "New skill: Grounding. Congratulations, you are part of the circuit."
- **Trained by:** lightning, shocks and live wires you live through.
- **Unlocks:** 20 Tingle: every ten seconds, one hit of lightning harm is halved. 45 Earth Wire: allies within 4 blocks
  take a quarter less lightning harm. 70 Breaker: at under a quarter of your health, lightning can't hurt you for five
  seconds, once a minute. 99 Faraday: storms and live wires can't hurt you.
- **Branch, Current:** 15 Rubber Soles (a shock can't slow you) · 30 Jump Start (touch a stopped machine after a shock and
  it runs for a minute) · 50 Arc (half of a shock you take jumps to the nearest foe) · 70 Lightning Rod (hold up a metal
  blade in a storm and the next strike comes to you) · 90 Overload (a foe that shocks you is shocked back).
- **Bonus:** −40% lightning harm.

### Antivenom

- **Line:** "New skill: Antivenom. Built up one sip at a time. Some of the sips were mistakes."
- **Trained by:** poison and venom harm you live through.
- **Unlocks:** 20 Queasy: every ten seconds, one hit of poison harm is halved. 45 Taster: allies within 4 blocks take a
  quarter less poison harm. 70 Purge: at under a quarter of your health, poison can't hurt you for five seconds, once a
  minute. 99 Mithridate: poison with no foe behind it can't hurt you.
- **Branch, Dose:** 15 Strong Stomach (spoiled food can't poison you) · 30 Spit It Out (sneak and use an empty hand to
  spit your poison at a foe) · 50 Milking (a venomous beast you kill gives its venom) · 70 Suck It Out (use an empty hand
  on a poisoned ally to take the poison yourself) · 90 Venomous (while you're poisoned, your bare hands poison).
- **Bonus:** −40% poison harm.

### Corrosion

- **Line:** "New skill: Corrosion. It went through your boots. Then it met you."
- **Trained by:** acid harm you live through.
- **Unlocks:** 20 Rinse: every ten seconds, one hit of acid harm is halved. 45 Splash Guard: allies within 4 blocks take a
  quarter less acid harm. 70 Neutralise: at under a quarter of your health, acid can't hurt you for five seconds, once a
  minute. 99 Alkahest: acid with no foe behind it can't hurt you.
- **Branch, Solvent:** 15 Wash Off (water clears acid from you at once) · 30 Splash Back (acid you take spatters the foe
  beside you) · 50 Etch (a vial of acid opens a lock) · 70 Good Catch (catch a thrown vial in an empty hand) · 90 Pitted
  (your hits eat a foe's armour after acid has touched you).
- **Bonus:** −40% acid harm.

### Rotproof

- **Line:** "New skill: Rotproof. Something is trying to kill you slowly. You have declined."
- **Trained by:** withering, blood and soul harm you live through.
- **Unlocks:** 20 Pallor: every ten seconds, one hit of decay harm is halved. 45 Vigil: allies within 4 blocks take a
  quarter less decay harm. 70 Not Yet: at under a quarter of your health, decay can't hurt you for five seconds, once a
  minute. 99 Embalmed: decay with no foe behind it can't hurt you.
- **Branch, Decay:** 15 Bleed It Out (sneak by a fire and withering ends) · 30 Sour Blood (whatever drinks your blood
  sickens) · 50 Grave Dirt (the dead notice you later) · 70 Pass It On (your next hit gives your withering to the foe) ·
  90 Already Dead (the first withering each day doesn't take).
- **Bonus:** −40% decay harm.

### Spellshock

- **Line:** "New skill: Spellshock. Hit by enough spells to tell them apart by smell."
- **Trained by:** spell, harming potion and Resonance harm you live through.
- **Unlocks:** 20 Numb: every ten seconds, one hit of arcane harm is halved. 45 Lee: allies within 4 blocks take a quarter
  less arcane harm. 70 Blank: at under a quarter of your health, arcane harm can't hurt you for five seconds, once a
  minute. 99 Dead Zone: arcane harm with no foe behind it can't hurt you, and Resonance sickness can't set in.
- **Branch, Static:** 15 Hold the Thought (a spell that hits you can't break yours) · 30 Read It (you see the name of a
  spell that hits you) · 50 Drink It In (a spell you survive gives back a little mana) · 70 Return to Sender (a spell that
  just misses you turns on its caster) · 90 Dead Air (for two seconds after a spell hits you, no other can).
- **Bonus:** −40% arcane harm.

### Deep Breaths

- **Line:** "New skill: Deep Breaths. The air here is mostly other things. You are learning which."
- **Trained by:** sandstorm grit, smoke, dust and choking you live through.
- **Unlocks:** 20 Cough: every ten seconds, one hit of foul air harm is halved. 45 Clear a Space: allies within 4 blocks
  take a quarter less foul air harm. 70 Second Wind: at under a quarter of your health, foul air can't hurt you for five
  seconds, once a minute. 99 Iron Lungs: foul air can't hurt you, and lung sickness can't set in.
- **Branch, Lungs:** 15 Wet Rag (a cloth held to your mouth keeps dust out) · 30 Smoke Sight (you see through smoke) · 50
  Fan It Out (swing to blow smoke or gas out of the way) · 70 Share a Breath (use an empty hand on a choking ally to clear
  their lungs) · 90 Blow It Back (breathe a cloud you stand in at a foe).
- **Bonus:** −40% foul air harm.

### Afterglow

- **Line:** "New skill: Afterglow. Please stop standing near the glowing rock."
- **Trained by:** radiation you live through.
- **Unlocks:** 20 Background: every ten seconds, one hit of radiation harm is halved. 45 Lead Friend: allies within 4
  blocks take a quarter less radiation. 70 Shed: at under a quarter of your health, radiation can't hurt you for five
  seconds, once a minute. 99 Half-Life: radiation can't hurt you, and radiation sickness can't set in.
- **Branch, Decay Chain:** 15 Hear It Tick (you hear a hot spot before you reach it) · 30 Glow (you light the dark while
  you carry a dose) · 50 Wash It Off (water takes the dose off your skin) · 70 Take Their Dose (use an empty hand on an
  irradiated ally to take half of it) · 90 Hot Touch (while you carry a dose, your hits give some of it).
- **Bonus:** −40% radiation harm.

### Under Pressure

- **Line:** "New skill: Under Pressure. It pushes. You push back. So far, a draw."
- **Trained by:** pressure you live through.
- **Unlocks:** 20 Pop: every ten seconds, one hit of pressure harm is halved. 45 Dive Buddy: allies within 4 blocks take a
  quarter less pressure harm. 70 Compose Yourself: at under a quarter of your health, pressure can't hurt you for five
  seconds, once a minute. 99 Bathysphere: pressure can't hurt you, and pressure sickness can't set in.
- **Branch, Depth:** 15 Equalise (sneak and your ears clear, so rising fast does no harm) · 30 Trench Legs (you walk the
  deep floor at a land pace) · 50 Pass the Air (use an empty hand on an ally underwater to share your breath) · 70 Tremor
  (you feel big creatures move in the water) · 90 Pop the Cork (surface fast and foes near you are thrown back).
- **Bonus:** −40% pressure harm.

### Jumping

- **Line:** "New skill: Jumping. You left the ground. It was temporary."
- **Trained by:** jumps that clear three blocks or land you a block higher.
- **Unlocks:** 20 Bent Knees: you can drop a block farther before it hurts. 45 Step Up: at a sprint you step up whole
  blocks. 70 Hang Time: at a sprint you fall slower. 99 High Jump: crouch still for a second and your next jump goes twice
  as high.
- **Branch, Air Time:** 15 Hop To It (jumping costs no stamina) · 30 Ledge Vault (a jump that meets a ledge carries you
  straight over its lip, with no hang) · 50 Bounce (land on a foe and you bounce off it) · 70 Wall Kick (at the top of a jump against a wall, kick once more straight up it) · 90 Pounce (jump
  onto a foe from above and it's knocked down).
- **Bonus:** +15% jump height.

### Sneaking

- **Line:** "New skill: Sneaking. Nobody saw that. Possibly including you."
- **Trained by:** moving at a crouch in sight of hostiles that aren't after you.
- **Unlocks:** 20 Duck Walk: you sneak half again as fast. 45 Dark Corner: in the dark, hostiles see a sneaker from half as
  far. 70 From Behind: sneaking, your first hit on a foe that isn't after you does half again as much. 99 Furniture:
  crouched and still, hostiles can't see you.
- **Branch, Shadows:** 15 Soft Feet (sneaking, you set off no pressure plates or tripwires) · 30 Distraction (throw a stone
  and heads turn to it) · 50 Cling (sneak against a wall and patrols walk past) · 70 Tail (a foe you follow unseen for ten
  seconds is marked) · 90 Vanish (break a foe's sight while sneaking and it loses you at once).
- **Bonus:** −30% sight range of hostiles while sneaking.

### Sprinting

- **Line:** "New skill: Sprinting. Running, but with commitment."
- **Trained by:** distance sprinted.
- **Unlocks:** 20 Shake It Off: Slowness can't take hold while you sprint. 45 Sure-Footed: soft ground can't slow your
  sprint. 70 Moving Target: at a sprint, arrows and bolts hurt a quarter less. 99 Blur: at a sprint, blows hurt a quarter
  less.
- **Branch, Stride:** 15 Corner (turn at a sprint without slowing) · 30 Barge (sprint into a foe and it's shoved aside) ·
  50 Kick Up Dust (start a sprint and foes behind you lose sight of you for a second) · 70 Slide (crouch at a sprint to
  slide under a low gap) · 90 Relay (an ally you sprint past runs as fast as you for ten seconds).
- **Bonus:** −25% stamina spent sprinting.

### Recovery

- **Line:** "New skill: Recovery. You sat down and got better. Doctors hate this."
- **Trained by:** health you get back.
- **Unlocks:** 20 Comfort Food: eating at under half your health mends a heart. 45 Sleep It Off: waking from a night's
  sleep mends every wound. 70 Fresh Start: waking from a night's sleep ends Poison, Wither, Weakness and Slowness. 99
  Second Heart: healing past full leaves up to two extra hearts.
- **Branch, Mending:** 15 Put Your Feet Up (sitting by a fire mends you slowly) · 30 Scab Over (bleeding stops sooner when
  you stand still) · 50 Walk It Off (a hurt leg mends as you walk) · 70 Warm Blood (you mend in the cold) · 90 Back for
  More (the first time you're whole again after a fight, your stamina fills).
- **Bonus:** +25% healing.

## Collision check

| New | Near | Split |
| --- | --- | --- |
| Resilience | Sentinel, Last Legs | Any harm; Sentinel is armour, Last Legs is harm near death |
| Affinities | Worn pips (resistances.md), Shivering | Pips are worn, an affinity is learned; they multiply. Cold is Shivering's |
| Deep Breaths | Swimming's breath | Foul air, not water |
| Under Pressure | Swimming | Depth, not distance |
| Jumping | Agility (climb, vault), Falling | Taking off; Agility is moves on walls, Falling is landing badly |
| Sneaking | Burglary, Disguise, Hunting's Still Hunt | Hostiles anywhere; Burglary is houses, Disguise a head worn, Still Hunt animals |
| Sprinting | Agility, Running Away | Distance; Agility is moves, Running Away is escape |
| Recovery | Napping, Eating, Last Legs | Healing itself; Napping is the nap, Eating the meal |
