# Techniques

A **technique** is a full-body player animation that every viewer sees, with named **marks** the server acts on, so
a use-key action's effect lands on the right frame: the throw leaves the hand on `release`, the blow lands on `hit`.
It lives in Exile Core (`mods/exile-core/.../technique/`, #1457) and knows nothing of any one mod: any
playerAnimator animation can be a technique's body.

## The data

`data/<ns>/exile/techniques/<id>.json`; the technique's id is `<ns>:<id>`.

```json
{
  "animation": "bettercombat:one_handed_slam",
  "priority": 1500,
  "speed": 1.25,
  "fade_in": 2,
  "fade_out": 4,
  "marks": { "release": 11 },
  "length": 20
}
```

| Field | Default | Meaning |
| --- | --- | --- |
| `animation` | required | A playerAnimator animation id: `bettercombat:*`, `celestisynth:cs_*` (after the port, #1453), or our own `exile_core:*` under `assets/exile_core/player_animations/` (Blockbench's animation plugin). |
| `priority` | 1500 | The animation layer. Higher draws over lower; Better Combat's swings sit near 1000, so the default covers them. |
| `speed` | 1.0 | Playback speed. |
| `fade_in` / `fade_out` | 2 / 4 | Ticks blending in, and out when cut short. |
| `marks` | none | Named moments, in **animation** ticks. The server fires each at `ceil(tick / speed)` server ticks. |
| `length` | last mark + 1 | Animation ticks until the technique ends on its own. |

Animation ids are checked on the client only: a missing one logs a warning there and plays nothing, while the
server's marks still fire.

## The API (server)

```java
Techniques.play(serverPlayer, id, (player, mark) -> { if (mark.equals("hit")) strike(player); });
Techniques.play(serverPlayer, id);              // animation only
Techniques.stop(serverPlayer);                  // cut short
Techniques.running(serverPlayer);               // id or null
```

`play` returns false, and does nothing, when no technique has that id. The `TechniqueListener` gets `onMark` per mark
in tick order (tick-0 marks fire before `play` returns), then exactly one of `onEnd` or `onCancel(player, why)`.

One technique runs per player. It is cut short (`onCancel`, with the reason) when the player dies, changes hotbar
slot or swaps hands (`SWAPPED`), changes dimension, logs out, another technique starts over it (`REPLACED`), or code
calls `stop`. Marks not yet reached never fire, so a listener that holds something back (a projectile, a charge)
gives it back in `onCancel`.

The client side: an S2C `exile_core:technique` payload goes to the player and everyone tracking them; each client
plays it on a playerAnimator `ModifierLayer` per priority, added to the player's stack through
`PlayerAnimationAccess`. playerAnimator is a required dependency of Exile Core (the pack ships it on both sides;
Better Combat needs it too).

## Consumers

- **Thrown weapons** (`ThrowRelease`). A projectile whose type is in `exile_core:projectiles/technique_throw`
  (Tinkers' `tconstruct:thrown_tool`: the javelin) is held back when a player throws it, technique
  `exile_core:throw` plays, and on `release` it joins the world at the hand, flying where the player looks then. Cut
  short, it drops at their feet. Remove the technique file and throws are instant again. The throwing knife (#542)
  joins by adding its entity type to the tag; when the port lands, `exile_core:throw` can switch its animation to
  `celestisynth:cs_crescentia_throw`.
- **Prefabs' born skills** (#1454). A prefab plan (`exile_tinkers/prefab_plans/*.json`) may name a `"technique"`; the
  born trait's use-key hook reads it with `PrefabPlans.techniqueFor(item)` and plays it, doing its effect on the marks.
- Next (`docs/progression/combat-classes.md`): the sling wind-up, the quarterstaff parry, the Rogue's stealth strike
  (#1446), the Sentinel's taunt, Displace's lunge. Each is a technique file and a `play` call at its use-key hook.

Not for mobs or bosses: playerAnimator animates player models only.
