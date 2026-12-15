# Forms: werewolf, vampire, lich

Ian, 2026-11-30: "Transformations like werewolfs, vampires and liches should exist and should have perk trees that
appear with their transforms."

A **form** is a state the player is in, not an item or a class. Each form is its own skill (Odd area) with a full
tree: a free root, three branches of five nodes at 15, 30, 50, 70 and 90, unlocks at 20, 45, 70 and 99, and a flat
bonus. **The tree appears with the form**: the Ledger and the level-up draft skip a form's skill while the player lacks
the form, and taking the form the first time discovers the skill with a line in chat. Lifting a form keeps its XP and
taken perks; they come back if the form does.

Code: `mods/exile-core/.../forms/` (`Forms`, `FormTable`, `FormState`, `Werewolf`, `Vampire`, `Lich`,
`FormsGameTest`). Data: `exile/forms/<form>.json` (what each form is to the general systems), `exile/skills/
{werewolf,vampire,lich}.json` (the trees), `exile/act_xp/forms.json` (what trains them),
`tags/entity_type/forms/werewolf_carriers.json`, and three brews in `tools/alchemy_more.py`.

## The three forms

| Form | Act | Taken | Lifted | Its verb | Its price | Trained by |
| --- | --- | --- | --- | --- | --- | --- |
| Werewolf | 2-3 | A dire wolf's or hostile wolf's bite at night (1 in 4) | Wolfsbane draught (Act 2: gravebell, silver dust) | **The turn**: on a full-moon night the beast comes out, strong, fast and night-sighted; hits land harder by `werewolf.beast_damage` | The turn isn't yours to choose (until Call the Change, 45); silver bites | The turn (once a night), kills as a werewolf |
| Vampire | 5 | Drinking the Sanguine draught (gravewater, Act 5: raw meat, cinderbloom). Only drunk: a thrown one turns nobody | Dawn draught (Act 5: sunwort, silver dust) | **Feed**: crouch with an empty hand on a living creature (not a player, not the undead) to drink, healing by `vampire.feed_heal` | The sun burns you bareheaded under an open sky; a day unfed leaves you weak and slow; silver bites | Feeding, kills as a vampire |
| Lich | 8 | Goety's Potion of Transformation (necroturgy ritual) | Goety's own | **No body**: no bodily needs, the multiplier from the home alone (#669); spells land harder by `lich.spell_damage` | Goety's: the sun, and holy things | Kills as a lich (Goety's foci still train Channeling and Summoning) |

Forms show on the body to everyone near (`forms/BeastSync`): the werewolf's beast shape as a great wolf (#1110), and
the vampire's pallor, drawn as its built look on the palest tone of its own family with red irises and fangs (two
points under the mouth, one layer over any species' face, #3059), from the look kit's art (`forms/client/VampireLook`,
#2838; an account's own skin has no tones and shows nothing). A townsperson or traveller who says they are a vampire
(`Wearer.affliction`) is drawn by the same two steps in the folk renderer.

With Werewolves and Vampirism loaded (the pack), the body still follows the species (#3059). Werewolves' beast and
four-legged forms take the look's coat colour (`LookKit.coat`: the hair's, else the skin's, multiplied into
Werewolves' white fur, `forms/client/BeastCoat` and `mixin/compat/werewolves/client/BeastCoatMixin`), the look's
ears and horns stand on the beast's head and its tail on the beast's hip, and the wolf's own ears or tail give way to
the species' own. Vampirism's vampires, hunters, their elders, trainers and task masters, and its bitten and angry
villagers are folk (Commons' `client/VampirismFolkRenderer`): a species from their id (`Looks.anyone`, human half
the time), dressed by role from `exile_looks/afflicted.json` (dark coats and cravats; broad hats, long coats and
bandoliers), and the vampires are pale, red-eyed and fanged as a vampire player is. The baron and the minions keep
Vampirism's renderers.

Vampire and lich have no bodily needs (the form table's `needs_off`); the werewolf keeps them. Silver oil, the Act 2
coating that already bit the undead, bites werewolves and vampires too (`silver_bane`).

## The trees

Every node is a verb (README rule 2). The flat bonuses are live; the unlocks and nodes are the design, wired the way
the niche skills' are (see Open work).

**Werewolf.** Unlocks: Keen Nose (20: in beast shape, wounded creatures within 16 blocks show through walls), Call
the Change (45: turn on any night), Pack Howl (70: tamed wolves within 64 blocks get up and come), Master of the Moon
(99: the beast comes only when called). The howl is a pose, not a key: crouch on an Overworld night and look straight
up for two seconds (`forms/WerewolfUnlocks`, #1107). Branches: **Hunter** (Scent Trail, Pounce, Hamstring, Run Them Down, Apex),
**Pack** (Wolf Kin, Alpha's Call, Moonsworn: pass the curse to a *willing* friend, Pack Tactics, Lord of the Hunt),
**Feral** (Claws, Shrug Off, Moonlit Mending, Silverscar, Undying Beast).

**Vampire.** Unlocks (`forms/VampireUnlocks`, #1108): Dark Sight (20: you see as by day wherever the sun does not reach
you), Coffin Rest (45: by day a bed no daylight reaches takes you, and you rise at dusk; if every sleeper rests so, the
clock runs on to that dusk), Bat Form (70: at night, jump while crouched to break into bats for three seconds, unseen
and flying where you look, then drift down; once every thirty seconds, and a blow ends it), Daywalker (99: bare-headed
under the sun you are weakened, not burnt). Branches: **Thrall** (Mesmerize, Enthrall, Blood Bond, Command, Master of the House),
**Hemomancy** (Blood Sense, Crimson Lash, Blood Ward, Hemorrhage, Sanguine Tide), **Shade** (Shadow Walk, Wall Crawl,
Shroud, Fade, Lord of Night).

**Lich.** Unlocks: Grave Sight (20: undead and spirits within 24 blocks show through walls), Phylactery (45: crouch
and use a gem on a block in your own home; you rise on it while it stands), Command Undead (70: wild undead within 16
blocks join your battle for a minute), Archlich (99: an empty hand on the phylactery raises four wither skeletons that
guard it for good, refilled once a day) (`forms/LichUnlocks`, #1109). Branches: **Necromancy** (Grave Calling, Bone Armour, Corpse Burst, Legion, Lord of Bones),
**Soulcraft** (Reap, Soul Lantern, Drain, Soul Shield, Soul Storm), **Dread** (Frightful Presence, Chill Touch,
Withering Gaze, Death's Door, Undead Dominion).

## Calls (defaults applied; DESIGN-CALLS § forms)

1. **Native, not Vampirism or Werewolves: Become a Beast.** Both bring their own levels and skill trees, a second
   skill system beside Exile Core's (rule 1, one mod per job). Forms plug into the skills, the body's needs, alchemy
   and silver oil that already exist. Goety keeps the lich, which it already does well.
2. **One general mechanism.** A form is a row in `exile/forms`; a mod's form registers a test (`Forms.source`). A
   fourth form (a ghoul, a dryad) is a data file, a skill file and its verb's code.
3. **Catching the werewolf is an accident, the vampire a choice, the lich a reward.** The bite is the folklore; the
   vampire's Sanguine draught is drunk on purpose, as the lich's potion is, because it trades the body for the sun.
4. **Every form can be lifted** except the lich (Goety's), so no one is stuck with a curse they didn't want.
5. **Silver is the bane** through the existing silver oil, not a new weapon line (rule 11: silver's verb is the bane).
6. **Form skills sit in the Odd area.** A Forms spread in the Ledger is a follow-up.
