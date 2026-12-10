# Niche skills: wave 8 (Bravery)

Ian, 2026-12-02: "The screen shake and white border effect is intense. I would also like it to soften with a bravery
skill perhaps". The effect is First Aid's adrenaline display, and Perception's shake on loud sounds comes on top. Both
are softer for everyone now, and Bravery takes off the rest. Every unlock, perk and bonus acts (`skills/Bravery`). Same
rules and format as [wave 1](skills-niche.md).

### Bravery

- **Line:** "New skill: Bravery. You saw how big it was and hit it anyway. Interesting."
- **Trained by:** a blow landed on a boss or a hostile with at least twice your health, or on any hostile while three
  or more hunt you (`LivingDamageEvent.Post`).
- **Unlocks:** 20 Unflinching: a shot that just misses you no longer jolts your view. 45 Clear Ears: a fight no longer
  muffles what you hear. 70 Clear Eyes: a fight no longer blurs or greys your view. 99 Fearless: a fight never shakes,
  blurs or muffles you.
- **Branch, Nerve:** 15 First In (your first blow on an unhurt foe with twice your health draws it to you and staggers
  it) · 30 Step In (a hostile that turns on an ally under half health within 6 blocks turns on you instead) · 50
  Outnumbered (with three or more hostiles on you, Weakness and Slowness can't take hold) · 70 Lead by Example (hit a
  foe with twice your health and allies within 8 blocks see as steadily as you do for 10 seconds) · 90 Don't Look Away
  (a foe with twice your health can't heal for 5 seconds after you hit it).
- **Bonus:** −70% shake, blur and muffle in a fight.

## How strong the effect is

| Effect | As shipped | For everyone now | Bravery 50 | Bravery 98 | Bravery 99 |
| --- | --- | --- | --- | --- | --- |
| First Aid: adrenaline blur and grey, sway, muffled sound | 75% | 30% (`pack/config/firstaid-server.toml`) | 19.5% | 9.2% | none |
| First Aid: pain blur, the medicines' colour | 100% | 30% (`PainDisplayMixin`) | 30% | 30% | 30% |
| Perception: shake on loud sounds | 100% | 50% (`Bravery.ClientState.PERCEPTION`) | 32.5% | 15.4% | none |
| Monster Expansion: shake from a great beast's roar | 100% | 100% (a boss cue) | 65% | 30.7% | none |

What adrenaline does (pain relief, its tiers) is untouched; only what it draws changes. Pain is wounds, not fear, so
Bravery leaves it: the blur is softer for everyone (Ian, 2 Dec 2026), and the narrowed view stays. First Aid's
overlays (pale rim, wash, red edge, vignettes, death-danger tint, downed bars) are off for everyone (Ian, 7 Dec 2026:
"keep everything except the overlays"; `StatusOverlayMixin`); Clear Eyes moved from the wash to the blur and grey.

## Collision check

| New | Near | Split |
| --- | --- | --- |
| Bravery | Last Legs | Facing what's bigger than you; Last Legs is surviving nearly dead |
| Bravery | Running Away | Opposites: one trains on hitting, the other on being lost |
| Step In | Sentinel's War Cry, Interpose | Passive, for an ally under half health; War Cry is a shout, Interpose a dash |
| First In | Sentinel's Rebuff, Last Legs' Cornered | The opening blow only |
| Outnumbered | Last Legs' Bite the Bullet, the boon Unshaken | Weakness and Slowness in a crowd; theirs are wounds at low health, and nausea, blindness and darkness |
| Don't Look Away | Spellcraft's Holy (undead can't heal) | Any foe with twice your health, by a blow |
