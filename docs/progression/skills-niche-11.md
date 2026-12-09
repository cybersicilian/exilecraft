# Bonus skills: Social and Overachiever

Ian, 2026-12-03: "Social", which has to do with playing in a party, and "Overachiever", for getting XP beyond level 99
in a skill. Neither counts toward the scaling for level 999: a player reaches 999 without them.

**What a bonus skill is.** Its skill file carries `"character_level": false` (the generator writes it from the
"Character level: no" bullet). The skill trains, levels, deals perks in the level-up draft and gives its flat bonuses
like any other, but it gives no character XP and is left out of the count that scales the curve (`Skill.levelled`,
`CharacterLevel.skills`, `Progress.characterXp`). So level 999 is still exactly every levelled skill at 99. A bonus
skill nests under no superskill on purpose: a superskill follows the average of the skills under it, so one under
Socialite would make Social part of the way to 999 again. The Ledger lists them with the loose skills, last.

Both feed each other the plain way: Social XP past 99 trains Overachiever like any skill's, and Social never trains from
Social or Overachiever XP.

Social's bonus, party XP, is the party's: every member near you earns that much more skill XP (the best Social near
counts, never several stacked). Overachiever's, legendary XP, is more XP in a skill made Legendary, for the climb back.

The perks and the fixed unlocks act (#2104): Social's unlocks and Warm Welcome in `skills/SocialUnlocks` (Warm Welcome
shares the host's map places with Exile Wilderness, charted), its field perks in `SocialFieldPerks` and `AlongsidePerks`;
Overachiever's in `skills/Overachiever` (Humblebrag's townsfolk in Commons' `world/Humblebrag`; Teacher's Pet and Encore
through `Progress.makeLegendary`). The XP sources and the flat bonuses are hooked in `ExileXp.award`.

### Social

- **Line:** "New skill: Social. You did something with other people and everyone came back. Mostly."
- **Character level:** no
- **Trained by:** any skill XP earned with a party member within the party's share range (48 blocks by default, the
  server's `shareRange`): a tenth of that award's base XP again as Social XP, through the usual meals and home
  multiplier. Social and Overachiever XP don't train it.
- **Unlocks:** 20 Headcount: your party members' health shows beside them on the compass bar. 45 Shared Plate: a meal
  you eat with a party member near gives them a quarter of its calories too. 70 Second Wind: when a party member near
  you goes down, you get a burst of stamina. 99 Old Friends: a party member you've travelled with for ten hours keeps
  your Social bonus wherever they are.
- **Branch, Company:** 15 Warm Welcome (someone who joins your party gets your map markers) · 30 Watch Your Back (a
  foe that hits a party member near you glows for you for five seconds) · 50 Pass It Over (an item you throw toward a
  party member within 16 blocks lands in their hands) · 70 Tag Team (a foe a party member hit in the last two seconds
  takes 10% more from you) · 90 Never Alone (once a day, going down with a party member near brings you back up with a
  third of your health).
- **Bonus:** +10% party XP.

### Overachiever

- **Line:** "New skill: Overachiever. Level 99 was more of a suggestion."
- **Character level:** no
- **Trained by:** skill XP earned past level 99 in any other skill, point for point (`XpCurve.pastMax`): only the part
  of an award that crosses or lies past the 99 line, after the multipliers, never counted twice.
- **Unlocks:** 20 Show-Off: a skill page at 99 shows how far past it you've gone. 45 Extra Credit: a treatise read for
  a skill at 99 gives an Overachiever level instead. 70 Teacher's Pet: a skill you make Legendary starts again at 20
  instead of 15. 99 Valedictorian: your name has a gold mark on the tab list.
- **Branch, Extra Credit:** 15 Humblebrag (townsfolk who see you work a skill at 99 like you more) · 30 Study Group (a
  party member near you trains your skills at 99 10% faster) · 50 Muscle Memory (tools used for a skill at 99 wear 15%
  slower) · 70 No Days Off (hunger and thirst drop 10% slower while you train a skill at 99) · 90 Encore (a skill you
  make Legendary keeps one of its perks).
- **Bonus:** +10% legendary XP.
