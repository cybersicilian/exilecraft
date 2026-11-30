# Implants (Exile Core)

One implant system, slotted per body part (design bible: Body, movement and implants; issue #19). Core owns the
mechanism; CelesTech's fork and Oritech's augments join it as data and thin adapters.

## Rules

- Pure rules: `libs/exile-rules/.../rules/implant` (`ImplantKind`, `ImplantSpec`, `ImplantConfig`, `ImplantLoadout`).
- Parts reuse `BodyPart`. Kinds: optic = head, core = torso, servo = arms and legs.
- Each part holds `base_slots` implants (1). The implant frame adds `frame_slots` (1) to every part, once.
- An implant works at `strengthFloor + (1 - strengthFloor) * partHealthFraction` of its effect (floor 25%: a broken
  part keeps a quarter, a whole one all of it). Without First Aid there is no part health: full strength.
- Using an implant item puts it in the emptiest part that accepts it with a free slot, ties broken head, torso, right
  arm, left arm, right leg, left leg (so two servos fill both arms before either gets a second).
- Implants stay through death (attachment `copyOnDeath`): surgery is part of the body, not carried gear.

## Data: `data/<ns>/exile/implants/*.json`

```json
{
  "exile_core:servo": {
    "kind": "servo",
    "act": 7,
    "modifiers": [
      { "attribute": "minecraft:generic.attack_damage", "amount": 0.5, "operation": "add_value", "only": ["arm"] },
      { "attribute": "minecraft:generic.movement_speed", "amount": 0.03, "operation": "add_multiplied_base", "only": ["leg"] }
    ]
  }
}
```

- Key: the item that installs it. Any item with an entry works when used (right-click), from any mod.
- `kind`: `optic`, `core` or `servo`; or `parts`: a list of `head`, `torso`, `arm`, `leg`.
- `act`: information for progression and audits; not enforced.
- `modifiers[]`: `attribute` (registry id), `amount`, `operation` (`add_value`, `add_multiplied_base`,
  `add_multiplied_total`, or Minecraft's 0, 1, 2), optional `only` (part kinds the modifier applies to).
- Keys starting with `_` are comments. Bad entries are logged and skipped.
- Modifiers are transient, one per part/slot/modifier (`exile_core:implant/<part>/<slot>/<n>`), rewritten once a
  second and after every change, scaled by the part's health.

Core's examples (`exile_core:optic_lens`, `core_regulator`, `servo`, and the `implant_frame` item) use vanilla item
textures as placeholders (spyglass, comparator, repeater, item frame). Their numbers are placeholders too.

## Player interface

Use the item to fit it; use the frame to fit it (consumed, once). Take-off until the mirror block exists:
`/exile implant list`, `/exile implant remove <part> [slot]` (slots count from 1; omitted = the last). Messages are
`exile_core.implant.*` lang keys. Settings: `config/exile_core-implants.toml` (`strength_floor`, `base_slots`,
`frame_slots`, `install_cooldown_ticks`).

Code API: `com.cybersicilian.exile_core.implant.Implants` (`install`, `remove`, `fitFrame`, `apply`, `placement`).

## Plugging in other mods

**CelesTech fork (Act 8).** Give each implant item an entry in a data file of the shape above (the fork's own item
ids as keys). Nothing else is needed: using the item fits it through Core. The fork must stop doing its own
slotting and effect application (remove its install/tick code) so there is one system, not two. If its implants have
effects that are not attribute modifiers, the fork needs the stat hook below.

**Oritech augments (Act 7).** Oritech's augments are not items: they are `oritech:augment_data` recipes
(`data/oritech/recipe/augment/*.json`, e.g. `speedboost`: `minecraft:generic.movement_speed` +0.25 operation 1;
`hpboost`: `generic.max_health` +6 operation 0) that the Augment Station applies straight to the player. The adapter
must: (1) stop Oritech writing the effect itself when an augment is applied; (2) give the augment a physical result
item (or map the Augment Station's output to an item id with an entry here), choosing the part kind (`optic` for
nightvision, `servo` for speed, `core` for health); (3) copy the recipe's `effect` into `modifiers` (its
`attributeOperationType` is already 0, 1, 2); (4) call `Implants.install` with a part when the station finishes if
it applies without a held item. No Oritech ids are shipped yet, because no augment item exists in `mods/oritech`.

## Left

- CelesTech fork adapter; Oritech augment adapter (above).
- Mirror block (shows slots, take-off without commands) and worn-on-body rendering.
- Curios slots opened by the frame (the frame only adds implant slots so far).
- Stat hook: Core has no writable stat store (`ExileSkills.bonus` only reads skill levels), so definitions write
  attribute modifiers only. Exile stat keys such as `mining.dig_speed` need a "stat adder" the skills code reads.
- Talent-like effects (an implant granting a perk/verb), act gating, real art and a recipe for each item.
- The GameTest uses a `FakePlayer`: `makeMockServerPlayerInLevel()` throws on login with First Aid on the classpath.
