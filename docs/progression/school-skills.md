# Spell Schools

Use `/schools` to see marks and selected paths. Click a school to inspect both paths. Click a path to select it, or type its name, as in `/schools artifice builder`. The first path starts selected. You can switch freely without losing marks. Your choice takes effect on your next cast and survives death. Switching leaves existing effects and cooldowns alone.

Use `/schools tags` after casting an Ars Nouveau or Iron’s spell. The result shows the current appraisal, function, school tags, eligible links and unlocked effects. A new appraisal applies on the next cast. The last recipe stays available during the current player session.

## Earning Marks

Each cast earns one mark in every distinct school on the spell. A cast that reaches a threshold gets the perk immediately. Apprentice takes 100 marks, Adept 400, Expert 1,200 and Master 3,000. If you have a sworn tradition, its thresholds are halved. The school view shows your thresholds.

The Apprentice and Master perks apply on either path. Each path lists its Adept perk followed by its Expert perk. Earlier perks stay active. When a stronger version of a status applies, Minecraft uses the stronger effect.

| School | Apprentice | First Path · Adept → Expert | Second Path · Adept → Expert | Master |
| --- | --- | --- | --- | --- |
| Evocation | Jump Boost | Gale · Slow Falling → Speed | Force · Strength → Slow monsters | Absorption II |
| Lightning | Speed | Flash · Jump Boost → Invisibility | Conductor · Haste → Reveal monsters | Speed II |
| Ice | Thaw and extinguish | Glacier · Resistance → Absorption | Rime · Slow monsters → Water Breathing | Slowness IV on monsters |
| Nature | Water Breathing | Briar · Slow monsters → Weaken monsters | Bloom · Remove poison and wither → Regeneration | Regenerate teammates |
| Holy | Clear blindness and darkness | Mercy · Regeneration → Regenerate teammates | Vigil · Reveal monsters → Absorption | Resistance II |
| Fire | Fire Resistance | Cinder · Speed → Haste | Forge · Resistance → Strength | Strength II |
| Blood | Regeneration | Pulse · Speed → Reveal monsters | Pact · Weaken monsters → Strength | Regeneration II |
| Eldritch | Night Vision | Omen · Reveal monsters → Weaken monsters | Shroud · Invisibility → Clear blindness and darkness | Slowness IV on monsters |
| Ender | Slow Falling | Rift · Jump Boost → Speed | Void · Invisibility → Night Vision | Absorption II |
| Artifice | Haste | Miner · Night Vision → Water Breathing | Builder · Slow Falling → Resistance | Haste II |

## Cross-School Links

Reach Adept in both schools and cast one spell carrying both tags. A spell can activate several links. Casting separate spells in sequence does not combine their tags.

| Schools | Link | Extra Perk |
| --- | --- | --- |
| Fire + Ice | Thermal Shock | Weaken monsters |
| Ice + Artifice | Permafrost | Fire Resistance |
| Artifice + Lightning | Clockwork | Resistance II |
| Lightning + Nature | Living Current | Regeneration II |
| Nature + Holy | Sanctuary | Absorption II |
| Holy + Blood | Redemption | Remove poison and wither |
| Blood + Eldritch | Night Pact | Strength II |
| Eldritch + Ender | Event Horizon | Resistance II |
| Ender + Evocation | Folded Gust | Speed II |
| Evocation + Fire | Blast Wave | Reveal monsters |

Each distinct perk recharges for 12 seconds, shared across spells and schools. Monster effects reach hostile, non-allied mobs within six blocks for four seconds. Team regeneration reaches other allied players within six blocks. Night Vision lasts 16 seconds. Other timed benefits last six seconds. Cleansing and thawing happen immediately.

A matching function adds two seconds. Attack extends Strength, ward extends Resistance, Absorption and Fire Resistance, healing extends self Regeneration, movement extends Speed, Jump Boost, Invisibility and Slow Falling, control extends monster effects, summon extends team regeneration, and utility extends Haste, Water Breathing and Night Vision.

For example, a Fire spell appraised with Ice and control will trigger Thermal Shock at Adept in both schools. Nearby monsters get six seconds of Weakness. A second cast during the cooldown still earns marks.

## How Appraisal Works

Every spell keeps its native schools. Spells without a recognized school receive Artifice. Break, Harvest, Place Block, Interact, Redstone Signal and Smelt also add Artifice to mixed Ars spells. Focus and crystal requirements still use the original schools. A belt flask is an item and earns no spell school by itself.

The first cast uses local tags. Jev can add one school and assign a function. The server uses only ordered registry identifiers and native schools for appraisal. Renaming a spell leaves its tags intact. Completed answers are shared across the world. Missing keys, exhausted budgets, invalid replies and timeouts leave the local tags in effect.

The server can try one uncached recipe per 1,200 ticks across the world using the configured judge budget. A skipped recipe can be tried on a later cast. The world stores up to 4,096 answers in `exile_spell_tags`. Recipes over 64 parts or with invalid identifiers use local tags.
