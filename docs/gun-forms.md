# Gun forms: houses, parts, relics

Ian, 2026-11-29: "Gun components - i want you to go full borderlands on this shit." A gun is already put together from
three Tinkers parts on the assembly bench (barrel, lock, stock; [guns-and-brewing.md](guns-and-brewing.md)). Gun forms
make those parts the Borderlands kind: each part has a form, the gun's lock names its maker, every combination is
its own gun with its own generated name and rarity colour, and the best parts are relics only bosses drop.

What is borrowed is the genre's structure (makers with one gimmick each, mixed parts, prefixes, rarity colours,
boss-only uniques). Every name, house and relic is the pack's own.

## How it works

**A form is the shape you forge or carve.** The anvil's part wheel and the carving bench list each form as its own
row. A part made by a form's row carries `exile_tinkers:gun_form`. Plain rows (the original barrel, lock and stock)
make formless parts, so nothing that worked before changes.

**The lock is the house.** A lock's form is the gun's maker, and its signature is a *conditional* effect. Barrels and
stocks bring trade-offs, and any part mixes with any other. One gun has at most three forms.

**Names and rarity.** On the bench a gun is named `[prefix] [house] <gun>`: "Snub Kickwell Flintlock", "Long Endmark
Musket". The prefix is the barrel's form word, or the stock's when the barrel is plain. The name's colour is the gun's
grade: Worn (Rough), Common, Fine, Superior, Masterwork. Any relic part makes it a Relic, orange, named by the relic.
The tooltip shows the rarity, the maker, each part's form and what it does, and a relic's flavour line in red.

**Salvage is the loot.** Whole guns never drop (the gear rule). Parts do: a raider killed by a player drops a
salvaged part 5% of the time, made to a random form, of a random pack metal, wood or bone, at a weighted grade
(Rough 30, Plain 40, Fine 20, Superior 9, Masterwork 1). A boss drops its relic part 35% of the time, at Superior or
Masterwork. Salvaged parts go on the bench like any other.

## The houses (lock forms)

Each signature is a condition no Iron's modifier has, so a house never repeats a modifier's job (rule 1).

| House | Signature | When |
| --- | --- | --- |
| Kickwell | Throws you back with each shot; x1.6 damage in the air | always; airborne |
| Steadman | Steady fire tightens it: spread x0.35, recoil x0.5 | 4+ shots in 2 s |
| Harrow | x1.5 fire rate and quicker reloads on the run; scatters a little always | sprinting |
| Lastwick | The first shot after a pause: x1.75 damage, ricochets once | 1.5 s since the last shot |
| Spitefire | Rounds are not used up; x1.25 fire rate | at half health or less |
| Redhand | Full auto, x1.4 fire rate, half the reload | within 5 s of a kill |
| Bracewright | Every round fires twice, tighter | sneaking (braced) |
| Endmark | The last round hits for triple and pierces two | the gun's last round |

## Barrel and stock forms

| Part | Form (prefix) | Trade-off |
| --- | --- | --- |
| Barrel | Long | Faster, flatter rounds; slower fire. 4 ingots |
| Barrel | Snub | Faster fire, wider scatter, a little less damage. 2 ingots |
| Barrel | Heavy | x1.25 damage and a shove; slower fire and rounds. 4 ingots |
| Barrel | Ported | Half the recoil; slightly slower rounds. 3 ingots |
| Barrel | Coil | Loads from charge cells, never bullets (#1173, [ammo-and-turrets.md](ammo-and-turrets.md) § Charge cells); rounds x1.2 faster, fire x0.85. 4 ingots |
| Stock | Light (skeleton) | Quicker reloads, more kick |
| Stock | Steady (cheekpiece) | Tighter, less kick, slower reloads |
| Stock | Quick (pistol grip) | Faster fire, a little looser |
| Stock | Stalking (hooked) | Braced: x1.2 damage, tighter |

Barrel and stock forms are sidegrades, not tiers: each gives something and costs something, and none is better
than the plain part across the board (rule 2). The verbs are the houses' and the relics'.

## Relics (boss parts)

| Relic | Part | Boss | Effect | Flavour |
| --- | --- | --- | --- | --- |
| Last Toll | barrel | Tolling Ring | After a pause: x2.5 damage and a great shove; slow to fire | Stay down for the Hush. |
| Quenchbore | barrel | Foundry Keeper | x1.3 damage; held down it runs hot, faster and wilder | It glows before it bites. |
| Damper | stock | Slag Regent | Hurt: barely kicks, reloads in half the time, often spares the round | Choke the draught, and breathe. |
| Leeward | lock | Gale Orrery | Rounds barely drop and throw you back; in the air they split and seek | Find the lee. |
| Rimshot | barrel | Selenarch | Rounds throw the target back twice as far | Make it fall farther. |
| Gape | barrel | Ooze Regent | Rounds pass through two targets; slower rounds | Strike it from within. |
| Fellshot | barrel | Kaplan | Steady fire: x1.6 damage and through one target; kicks harder always | Cut what holds him. |
| Footlight | lock | Vohr Ym Terat | On the run: x1.4 damage and a tighter spread | Move the light. |
| Ploughshare | barrel | Mossback Engine | Braced: rounds pass through two targets and shove hard; slower to fire always | Lead it into the pier. |
| Tally | stock | Thrummother | The last round of a load: x2.2 damage and a shove; reloads quicker always | Count the buzzes. |

Every relic echoes its boss's signature verb (jump the toll and stay down; quench it; choke the draught; find the lee;
go inside; fell him stroke on stroke; move the light; lead its burrow; count her dance).
Later bosses get theirs as they are built ([#729](https://github.com/cybersicilian/exilecraft/issues/729)).

## Where it lives

- Rules (pure, tested): `libs/exile-rules/.../gunsmithing/GunForm.java` (stats, conditions, how effects combine and
  clamp, rarity). Tests: `GunFormTest`.
- Exile Tinkers `gunsmith/`: `GunForms` (the data), `GunBuild` (each part's form on the gun), `GunNames`,
  `ShotMemory` (when the shooter last fired and killed), `Salvage` (the loot function); the forge and carving bench
  stamp the form; `compat/irons` applies every effect per shot, `compat/ntgl` folds in the always-on ones at build and
  applies conditional damage and bullet speed to each round as it spawns.
- Data: `data/exile_tinkers/exile_tinkers/gun_forms/{lock,barrel,stock,relic}/`, the rows in `exile/forging/parts/`
  and `exile/knapping/`, `loot_modifiers/gun_{salvage,relics}.json`, entity tags `gun_salvage` and `relic_bearers`.
  All of it is written by `mods/exile-tinkers/tools/gen_gun_forms.py`; change the table there and re-run it.

A form file: `{"part": "lock", "house": true, "made": {"forging": "exile_tinkers:parts/gun_lock_kickwell"}, "effects":
[{"when": "airborne", "stat": "damage", "multiply": 1.6}]}`. `when` is one of always, braced, running, airborne,
hurt, sustained, patient, blooded, last_round; `stat` one of damage, bullet_speed, spread, fire_rate, reload, recoil,
projectiles, piercing, ricochet, seeking, knockback, gravity, ammo_save, blowback, auto. Another pack or mod adds
houses, forms and relics with data alone.

## Known limits

- **Create: Gunsmithing guns take conditional damage and bullet speed only.** NTGL reads a gun's numbers once, when
  it is built; each round then gets the shot's conditional damage and bullet speed as it spawns (`NtglGuns.perShot`).
  Conditional spread, fire rate, reload and projectiles stay build-time there, and ricochet, piercing, seeking, auto,
  ammo save, knockback and blowback are Iron's components with no NTGL counterpart (design call in
  docs/progression/DESIGN-CALLS.md, [#727](https://github.com/cybersicilian/exilecraft/issues/727)).
- **Each form is its own sprite** ([#728](https://github.com/cybersicilian/exilecraft/issues/728)). A part made to a
  form shows that form's shape: `gen_gun_forms.py` draws each form's sprite from the plain part's (the pixels its edit
  clears and adds) under `textures/item/gun/form/` with a Tinkers material model in `models/item/gun_form/`, and
  `gunsmith/client/GunFormModels` swaps it in for a part stamped with the form. Run `gen_part_sprites.py` after
  `gen_gun_forms.py` to recolour them per material. Relics keep the plain sprite. The stock is carved to its own drawn
  sprite (`gun/stock.png`), so the carving row is the sprite pixel for pixel.
- Houses are open from Act 1; they are sidegrades, so no act gate. Kills are seen on the server only, so the client
  never predicts Redhand. Salvaged parts record their Tinkers material as their metal.
- Boot test deferred to [#632](https://github.com/cybersicilian/exilecraft/issues/632).
