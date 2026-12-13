# The Mother, Buried Heart

**Rung / act / level band:** Act 5 side boss, beside the Slag Regent and the Gale Orrery (not a ladder gate, so she
stays off the Reckoning Board). Level band 360-450. **Fight:** 2 to 3 minutes, one long phase that tightens as her
remains fall. **Status:** new (2026-12-10, #3061). She comes from Vampirism (`vampirism:mother`, the block at the heart
of her chamber, and `vampirism:vulnerable_remains_dummy`, the creature each waking remains puts on itself to be
struck). Unlike the Dread Lich and the Dread Queen, her fight is **kept and layered**, not replaced: Vampirism's
chamber, remains, guards and drops stay, and our layer adds the boss rules on top.
**Signature verb:** bleed her roots. The Mother is not a creature you face but a heart buried in the root mass under a
vampire forest; she lives through her remains, scattered through the chamber. You win by cutting the remains, in the
order her pulse shows.

**Lever (a condition, #1130):** a remains takes full damage only while it is *drawing* (her pulse is in it); a dormant
remains takes a quarter. Anything that deals damage counts, whatever the source.

## Who she is

The forest's vampires did not come from nowhere. Under the oldest vampire forests the roots knotted round something
that had been buried for its own good, and it went on beating. Every sanguinare bite traces back to her. Ledger
margin: "Kill the root and the forest is only a forest."

## Summon and arena

- **Where.** The Mother's chamber (`structure:vampirism:mother`), a root-filled cave under a vampire forest, one per
  forest region. Vampirism places it; we keep it whole.
- **The call.** None to make: she wakes when a player enters her chamber, as Vampirism has it. That is her lead: the
  forest's fog, its cursed earth and its vampires all point down to her.
- **Arena rule.** Vampirism's: she never moves; her remains are fixed in the roots; leaving the chamber lets her rest.
- **Reset.** Vampirism's: with nobody in the chamber, her remains heal and fall dormant.

**Wreck and passives** ([roster](wreck-and-passives.md)). **Wreck: none** (her chamber is Vampirism's structure).
**At rest** the roots pulse faintly to a slow heartbeat. **In the fight** the heartbeat quickens as her remains fall.

## The fight (our layer)

- **Reveal.** The first remains to stir plays her intro (`exile_core:mother_reveal`, thick intro bars, her name stamped
  over the freeze-frame, **Buried Heart** under it) to everyone within 40 blocks; once a chamber every five minutes,
  short once seen. Built: `compat/vampirism/MotherReveal`.
- **Bar.** Vampirism's boss bar, drawn by our `BossBars` with **Buried Heart** under her name (the epithet key rides on
  `block.vampirism.mother`, the key her bar is named by; `entity.vampirism.vulnerable_remains_dummy` carries it too).
- **The pulse (tell).** One remains at a time draws: a red sap pulse climbs its roots for 40 ticks with a heartbeat at
  it, and it stays drawing for 120 ticks. Then the pulse moves on, never to the remains just struck. With half her
  remains gone the pulse moves every 80 ticks; with one left it never leaves it. A remains the pulse is still climbing
  to takes a quarter, like a dormant one. Built: `compat/vampirism/MotherFight` (#3161, not compiled).
- **Root lash (her one blow).** Floor roots lash where a player stands. Wind-up 20 ticks: the soil heaves and
  dark-red motes rise in a ring the size of the strike. Dodging it is a step. Every 100 ticks (60 with half her
  remains gone), radius 2, 12% of the struck player's health. Built: `MotherFight` (#3161, not compiled).
- **Guards.** Vampirism's Ancient Crystals (`remains_defender`) and Cryptwraiths stay as they are.
- **Own particles** (#2061): `exile_core:mother/pulse` and `exile_core:mother/lash`, never vanilla stand-ins. Built:
  Exile Core's own particle types, sprites pixeled by `tools/textures/mother_particles.py` (#3161).
- **The lever in code.** The blow is weighed in the dummy's own `hurt` (mixin `MotherRemainsHurtMixin`, by name), with
  the damage event as the fallback.

## Drops and material

- **Kept from Vampirism:** Mother Core (her core: the Fog Diffuser at the Arcana bench, a sunless area, and the Ancient
  Beacon), Ancient Trophy (`vampirism:mother_trophy`, her trophy), Vampire Soul.
- **Her material: Gloamroot**, the dark-red heartwood of her root mass. Its verb is **Taproot**: a foe it strikes is held
  to the ground for 2 seconds (it cannot jump, fly, climb or be knocked away). Not Ironwood's Deciduous, not the Heavy
  prefab's Immovable (which holds *you*), not Gravewax's Hush. Built (#3161, not compiled): the item
  `exile_tinkers:gloamroot`, 3 to 6 given up where her last remains is cut (dropped by `MotherFight`, never on a
  reset); the Tinkers material `exile_tinkers:gloamroot` (head, handle, binding, tier 3) with the trait
  `exile_tinkers:taproot`.
- Manifest: `docs/progression/ledger/bosses.csv`, her `mob:vampirism:vulnerable_remains_dummy` row.

## Finisher

None of her own: a remains breaks like a root torn out, and the last one takes the heartbeat with it.
