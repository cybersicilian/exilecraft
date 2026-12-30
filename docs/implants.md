# Implants (Exile Core)

One implant system, slotted per body part (design bible: Body, movement and implants; issue #19). Core owns the
mechanism and the body; CelesTech's implants (Acts 8-10) keep their own surgery and are scaled by Core's part health.

## Rules

- Pure rules: `libs/exile-rules/.../rules/implant` (`ImplantKind`, `ImplantSpec`, `ImplantConfig`, `ImplantLoadout`).
- Parts reuse `BodyPart`. Kinds: optic = head, core = torso, servo = arms and legs.
- **The frame on CelesTech's body (#3389).** CelesTech's surgery chair opens one socket per zone at level 1, two at
  level 2, three at level 3 (`ReglasZona.abiertos`). The fitted frame opens `frame_slots` (1) more in every zone,
  never past CelesTech's three (`ImplantConfig.sockets`, `CelestechImplants.sockets`): a level-1 chair works two
  sockets per zone, a level-2 chair three, and at level 3 the frame adds no socket. Only the socket count moves; the
  chair's level still gates each implant's tier, and CelesTech's energy core, one-implant-per-family and neural-load
  checks stand. The chair screen draws the extra socket and offers shelf implants for it (the frame flag is synced to
  the player's own client, `ImplantData.Sync`). Mixins: `celestech.ImplantFrameSocketsMixin` (the rule),
  `ImplantSurgeryPatientMixin` (names the patient in `OperacionesImplantes.instalar`), and the client's
  `SurgeryChairSocketsMixin` and `SurgeryChairScreenSocketsMixin`.
- Each Core adapter part holds `base_slots` implants (1); the frame adds `frame_slots` (1) to every Core adapter part,
  once. No pack content uses Core adapter implants today (#2969); the slots wait for any other mod's adapter.
- The fitted frame also adds two slots to the accessory pool (#2968; `Accessories.FRAME_POOL`), never past the pool's
  six (a Mantlefolk body, already at six, gains none). They are pool slots, not a slot kind of their own (Ian's "only
  these" slot list). A transient Curios modifier (`exile_core:pool/implant_frame`, `AccessoryPool.grow`), re-applied
  after login and respawn and once a second, so the slots last as long as the frame, which survives death.
- An implant works at `strengthFloor + (1 - strengthFloor) * partHealthFraction` of its effect (floor 25%: a broken
  part keeps a quarter, a whole one all of it). Without First Aid there is no part health: full strength.
- Using an implant item puts it in the emptiest part that accepts it with a free slot, ties broken head, torso, right
  arm, left arm, right leg, left leg (so two servos fill both arms before either gets a second).
- Implants stay through death (attachment `copyOnDeath`): surgery is part of the body, not carried gear.

## Limb Surgery

[Meatboy](emporium.md#limbs--cybernetics) changes one limb per signed order. Core checks the quoted
starting state and anatomy before invoking payment. The public `limbs` attachment survives death
and syncs appearance separately from the private frame. The low byte retains the original two-bit fields
in left arm, right arm, left leg, right leg order. Values 0–3 mean flesh, missing, power and
precision. Bits 8–11 extend the corresponding fields for Krakeni, Carcini, Ranari and Merrow
(codes 4–7). The first two fit arms and the last two fit legs. Bits 12–27 hold one four-bit quality per joint in the same order. Zero means plain.
Keep the kind and quality codes stable.
Characters without saved surgery default to flesh.

Mechanical limbs count toward Cybernetics. Living grafts follow the ordinary injury curve.
Their penalties stay fixed, and implant perks only affect machinery. Core sockets on a
missing limb go dormant and reject new implants. Replacing or grafting the limb reactivates
the saved sockets. CelesTech keeps its own zone rules. The mirror reports the current limb.

## Additional Anatomy

The Core player attachment `appendages` keeps the brow, back and spine independent of socket implants,
limb replacements and species anatomy. Each site uses a pair of bits at offsets 0, 2 and 4.
Zero means bare, including for older saves. Keep the site codes in `Appendages.Organ` stable.
The attachment survives death and syncs to tracking clients for the worn layer.
`Appendages.Change` checks the prior fit and site before invoking the payment callback.
Legends owns the trays and signed quotes. See [Eyes, Wings & Tails](emporium.md#eyes-wings--tails).

`GraftVerbs` runs on the server. Eyes contribute to private sight. Other reflexes use the existing
strike cooldowns, keyed by donor part so a second matching limb cannot double the rate.
The worn layer anchors the extra eye to the head and the wings and tail to the torso.
`tools/emporium/operating_theatre.py` draws their textures and the illustrated surgical records.

## Data: `data/<ns>/exile/implants/*.json`

```json
{
  "examplemod:servo": {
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
- `act`: information for progression and audits; never enforced. An implant reaches its act through its recipe and
  station, as everything else does (soft gates; DESIGN-CALLS "Implants: act is a label, the recipe is the gate").
- `modifiers[]`: `attribute` (registry id), `amount`, `operation` (`add_value`, `add_multiplied_base`,
  `add_multiplied_total`, or Minecraft's 0, 1, 2), optional `only` (part kinds the modifier applies to).
- Skill stats: a modifier on `exile_core:skill_level.<skill>` (`SkillLevels`) gives bonus levels to that skill's flat
  bonuses, e.g. `exile_core:skill_level.mining` raises `mining.dig_speed`, scaled by the part's health like any other.
- Keys starting with `_` are comments. Bad entries are logged and skipped.
- Modifiers are transient, one per part/slot/modifier (`exile_core:implant/<part>/<slot>/<n>`), rewritten once a
  second and after every change, scaled by the part's health.

Core ships no implants of its own (#2969, Ian 2026-12-11: CelesTech owns implants). Its placeholder optic lens, core
regulator and servo are cut; the table stays for any other mod or adapter, and `ImplantGameTest` defines its fixture
servo in code. The `implant_frame` item keeps a vanilla placeholder texture (item frame).

## Mana implants (CelesTech, #2990)

Iron's mana stats ride on three CelesTech implant families, through data overrides in
`datapacks/exile-progression/data/celestech/implantes/` (CelesTech's families are a Java enum, so new implant items
would need a fork; its effects are data). One flat bonus on every level of the family, scaled by part health like any
CelesTech effect (`CelestechImplants.scaled`):

| Family (zone) | Adds |
| --- | --- |
| Intuición (cortex) | `irons_spellbooks:max_mana` +100 |
| Metabolismo (torso) | `irons_spellbooks:mana_regen` +0.25 |
| Reflejos (nervous system) | `irons_spellbooks:cast_time_reduction` +0.1 |

They keep CelesTech's own recipes at its implant table (Acts 8-10) and its art.

## Player interface

Use a non-CelesTech adapter implant item or the frame to fit it (the frame is consumed once: one more socket in every
CelesTech zone up to three, two more accessory-pool slots per `#2968`, and an extra per-part adapter slot). The **implant mirror** (`exile_core:implant_mirror`,
#2967) is a standing mirror whose glass faces whoever places it: your reflection fills the glass the way the player
model fills its skin (head the top quarter; arms, torso, arms across the middle three eighths; legs below; your right
side on your right, `rules/implant/MirrorFace`). Use the glass on a part to read what is fitted there — both
CelesTech's implants mapped to that part and any Core adapter slot (`CelestechImplants.installedIn`) — and how well it
works at that part's health (`Cue.read`). Sneak-use it, empty-handed, to take out a non-CelesTech adapter implant into
your inventory; CelesTech's own implants are fitted and removed at CelesTech's implant table in a clean room. Use the
back or sides to read the whole body (`Cue.read`). Nothing fitted there: the empty knock (`Why.EMPTY`). Recipe: sticks,
a silver ingot (silver: mirrors and wards) and a glass pane; placeholder look (spruce and an iron plate) until #2071.

**Worn on the body** (#2967): fitted implants show on the player model in third person and to other players
(`implant/ImplantSync` sends each player's fitted implants by part to everyone who sees them; `implant/client/
ImplantWornLayer` draws them). Each shows as its own item at a fifth of an item's size, just off the skin: an optic
over an eye (then the other eye, then the temples), a core on the chest (then lower, then the back), a servo down the
outside of its arm or leg; up to four per part. CelesTech's implants show too, on the part their zone sits in (an arm
or leg implant on both sides). They sit under worn armour, so a covered part hides them. The item is the stand-in
look until implants have worn models.

Typed, the same two acts: `/exile implant list`, `/exile implant remove <part> [slot]` (slots count from 1; omitted =
the last); both share `ImplantCommand.entries` and `takeOut` with the mirror. Messages are `exile_core.implant.*` lang
keys. Settings: `config/exile_core-implants.toml` (`strength_floor`, `base_slots`, `frame_slots`,
`install_cooldown_ticks`).

Code API: `com.cybersicilian.exile_core.implant.Implants` (`install`, `remove`, `fitFrame`, `apply`, `placement`).

## Plugging in other mods

**CelesTech (Acts 8-10, #939).** CelesTech has no fork; Exile Core bridges it by string
(`implant/CelestechImplants`, mixins `celestech.ImplantStrengthMixin` and `LearningImplantMixin`). CelesTech keeps its
surgery: the implant table, the surgery chair, its zones, one implant per family (tiers II and III upgrade it in place)
and body energy. Core sets the strength: every attribute an implant writes passes through `CelestechImplants.scaled`,
times the same `strength` as Core's own implants, by the part its zone sits in (cortex and nerves the head; torso the
torso; arms and hands both arms, averaged; legs both legs; skeleton and skin the whole body). Once a second Core asks
CelesTech to rewrite its modifiers when a part's health has moved. The learning implant raises skill XP
(`ExileXp.boost`, its `xp` percent at the head's strength, paid per award from body energy) instead of vanilla XP.
CelesTech's implants count for Cybernetics training. **Field Recharge** moves whole FE from a held charge cell
to the Energy Core at a workbench. A full core takes nothing. **Tap to Wake** suspends the loadout without removing
it. While it sleeps, the passive energy tick skips implants, the active effects check fails and energy spending is
blocked. A pending charge for use before sleep can still settle. **Phantom Feel** estimates time to empty at the last
second's draw. **Hardened** restores full strength to powered modifiers for ten seconds following an electrical hit.

**Signal Boost** uses powered Intuition to outline enemies within eight blocks, including behind cover. **Uplink**
shares visible threats in front of the scout within sixteen blocks and any Signal Boost contacts with charged party
members within sixteen blocks. Both use the same private outlines as the character senses. **Interface** lets a
player with a charged core crouch and use an empty hand to reach an unlocked terminal up to eight blocks away.

**Oritech augments (Act 7).** Oritech's augments are not items: they are `oritech:augment_data` recipes
(`data/oritech/recipe/augment/*.json`, e.g. `speedboost`: `minecraft:generic.movement_speed` +0.25 operation 1;
`hpboost`: `generic.max_health` +6 operation 0) that the Augment Station applies straight to the player. The adapter
must: (1) stop Oritech writing the effect itself when an augment is applied; (2) give the augment a physical result
item (or map the Augment Station's output to an item id with an entry here), choosing the part kind (`optic` for
nightvision, `servo` for speed, `core` for health); (3) copy the recipe's `effect` into `modifiers` (its
`attributeOperationType` is already 0, 1, 2); (4) call `Implants.install` with a part when the station finishes if
it applies without a held item. No Oritech ids are shipped yet, because no augment item exists in `mods/oritech`.

## Left

- Oritech augment adapter (above), if Oritech's augments ever come back (they are cut: DESIGN-CALLS late-tech 4).
- Worn models of the implants' own and the mirror's real art (#2071); the mirror and the worn layer are in, neither
  yet tried in a dev client.
- Talent-like effects (an implant granting a perk/verb).
- The GameTest uses a `FakePlayer`: `makeMockServerPlayerInLevel()` throws on login with First Aid on the classpath.
