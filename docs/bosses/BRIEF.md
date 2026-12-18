# Boss plans: the shared brief

Every file in `docs/bosses/` is one boss's plan: its model, its attack patterns, its arena, its code. This brief holds
the rules they all follow, so a plan only says what is particular to its boss. Written 2026-11-29 for the first
planning pass (one agent per boss); `README.md` is the index and the cross-boss check.

## Where the roster comes from

- The ladder and each boss's place, summon, core and gate: the design document's Boss roster, archived in
  `docs/handoff/design-doc/02-whats-in-the-pack/03-celestech-evaluation.md` ("Boss roster", "Calamity and Thorium
  scale", "First wave", "The four Reaches and the Dark Realm"). The plan never changes a boss's rung, core or gate;
  if it thinks one is wrong, it says so under Open questions.
- Fight length and phase counts, boss health scaling (×(1 + 0.75 × (players − 1))), monster level scaling
  (1.045^(level − 1)): `docs/handoff/design-doc/01-design/02-skeuomorphic-first-surfaces-in-the-world.md` (Scaling,
  Bosses table: Acts 1-4 2-3 min, 1-2 phases; Acts 5-9 3-5 min, 2 phases; Reach bosses 5-8 min, 3 phases; the
  Hollow Star 12-15 min, 3+).
- The look per act and naming voice: `docs/handoff/design-doc/01-design/05-style-guide.md`.
- Issues that already carry a boss's draft: #13 (Splinter Matriarch, Mossback Engine), #53 (Thrummother), #55
  (Ooze Regent, Gleam Consort), #181 (Slag Regent, Gale Orrery), #182 (Echoes, Archon, Recurrence), #183
  (Resonance modes), #14 (Frontier art), #56 (Foundry guardians), #114 (boss progression hooks).
- Built bosses: `mods/exile-frontier/src/main/java/com/cybersicilian/exile_frontier/boss/` (Tolling Ring and bells,
  Foundry Keeper and cast copies, Slag Regent and molten globs, Gale Orrery and its planets, `Resonance`,
  `Recurrence`). Real models for the Tolling Ring, the bell and the Keeper are on local branch
  `claude/frontier-art-14` (`git show claude/frontier-art-14:<path>`; `client/model/*Model.java`,
  `*Animations.java`, `Keys.java`), with `tools/model-preview/` on that branch for offline posing.
- The boss ledger: `docs/progression/ledger/bosses.csv`.

## Rules every plan keeps

1. **Ours, not borrowed.** Calamity and Thorium give the ladder its shape, never names, sprites, bosses or attack
   lists. No boss is a reskin of a Terraria, Calamity, Thorium or other game's boss; name the inspiration only as a
   genre beat ("a slime king beat"), then make the fight about this pack's systems.
2. **One signature verb per boss.** Each boss teaches the group one thing no other boss on the ladder asks of them
   (jump the ring, keep moving, break line of sight, fight in the dark, read a rhythm...). Name it in one line. Two
   bosses with the same verb are a collision, like two materials with the same role.
   The verb is the lesson, not the tool: state its lever as a condition the boss checks (a flue with no open air,
   cold water on white-hot metal), so at least two lenses can meet it (hand, contraption, spell, servant).
   `docs/progression/README.md` § Principles; #1130.
3. **Memorable, substantial, epic and challenging (Ian, 29 Nov 2026).** Each fight is an event the group talks
   about afterwards, not a health bar with a few attacks.
   - **A set piece.** At least one moment players will remember: the arena transforms, the boss does something only
     it does, a phase change that plays like a scene. Name it under "The memorable moment".
   - **Substance.** Three to five attacks per phase, and phases that escalate: new attacks combine with old ones,
     the arena changes as the fight goes on, and the last phase is the hardest and most spectacular. Every attack
     still reads in one sentence. The boss is large and present, with a silhouette, sound and screen-filling moments
     that match its rung (a rung-1 boss is big for Act 1; the Hollow Star fills the sky).
   - **Challenge.** An on-band group of four should usually lose its first attempt and win once it has learned the
     fight. Mastery shows: a skilled group takes visibly less damage and finishes faster. Pressure comes from
     patterns, positioning and combinations, not from inflated health or damage numbers.
   - Reuse the pack's systems (Create, Tinkers, Resonance modes, Exile Core's limbs and Adrenaline, the Command Post,
     wiring) where they make the fight better, never as decoration. A plan is about 200 to 350 lines.
4. **Fair, as far as the player can tell (Ian, 29 Nov 2026).** Every death must feel like the player's own mistake.
   - Every attack has an honest tell: what you see and hear, and how many ticks before it lands, long enough to
     react to at that rung. Hitboxes match what is drawn. Nothing hits from off screen without a sound cue first.
   - The rules hold: the same tell always means the same attack. No random one-shots, no unavoidable damage, no
     stun-lock (after a stun or knockdown, a grace window). No attack that only punishes melee or only punishes
     range unless that is the boss's verb.
   - For each attack: the tell, what it does, and the counterplay. Combinations must still leave a way out; say what
     it is.
   - Each signature attack deals its own named damage type with a death line (#1483), so the death screen says
     what hit: `data/exile_frontier/damage_type/<boss>_<blow>.json`, `death.attack.exile_frontier.<boss>_<blow>`
     in the lang, tags for its kind (`minecraft:is_projectile`, `exile_core:resists/<element>`), dealt through
     `boss/BossDamage` (`blow` for its own body, `shot` for what it throws). A boss's attack slice lands them.
   - The boss may do things the player never sees (the Hollow counter, quiet tuning for group size, an arena that
     steers it), as long as nothing reads as cheating from the player's side.
5. **Arenas can't be cheesed.** Each fight has an arena rule: a leash (as the built bosses do), an answer to
   pillaring and digging in, and what happens to blocks placed mid-fight. Hollow mode seals the arena. The rule
   separates **cheese** (skipping the fight: pillaring out of reach, digging out, killing from outside the leash) from
   **creativity** (a pack system used inside the arena at its honest cost: a cannon you hauled in, a contraption on a
   damper, a servant on a wheel, a bucket on white-hot iron), and allows the second (#1130).
6. **Resonance modes.** Standard is the fight as written. Dissonant adds a third phase at a quarter health with new
   attacks (Reach bosses and the Hollow Star already have three phases: Dissonant changes or adds one) and one
   Dissonant-only Tinkers modifier drop. Hollow learns one counter per fight: name it ("stand still and it pours
   where you stand"). Read `boss/Resonance.java`.
7. **Models are Minecraft style.** Boxes only, Box UV, 1/16 texel (one pixel is 1/16 of a block at scale 1), no
   mixels (no part scaled to a different texel density), no meshes. Original designs drawn by vanilla's rules, never a
   recolour of a vanilla mob. Either typed `HierarchicalModel` classes with vanilla `AnimationDefinition` keyframes
   (as on `claude/frontier-art-14`), or GeckoLib 4.9.5 (already in the pack) where a boss needs what keyframes do
   badly: many bones, long blended attack chains, per-bone sound and particle keyframes (Ian, 2026-11-29). The box
   rules above hold either way: a GeckoLib `.geo.json` is still cubes only, Box UV, 1/16 texel. Pick one per boss
   and say why. Glow layers for emissive parts (Resonance's one colour is soft blue-white; on GeckoLib, an
   `AutoGlowingGeoLayer`). Big bosses may be several entities (multipart) when one box hierarchy can't move right;
   say why.
8. **Animations come from the server** as entity events (vanilla's 4 for melee; Frontier's own numbers from 70 on,
   see `Keys.java` on the art branch) or synced data, so every client sees the same tell at the same tick.
9. **Drops follow the pack's rules.** A core that opens the next tier, a Tinkers material (head, binding or armor,
   with a trait that is that material's one role), a trophy part, Apotheosis gems, money beads named in the boss's own table (a count of one bead, never a worth; Ian, 2026-12-13). No finished
   non-Tinkers weapon or armor. **And its spoils** (Ian, 2026-12-18: boss loot is unique and does something, as
   Terraria's does): six pieces found nowhere else, each with one verb taken from the fight: an arm for each
   archetype, a worn keepsake and an oddity; a kill always gives each player one they haven't had. The rule and
   every boss's six are in [spoils.md](spoils.md); a new boss adds its row to `docs/progression/boss_spoils.json`.
10. **Four players, scaled.** Tune for four with on-band gear; say what changes for one and for eight.
11. **Planning only.** Write only your own plan file. Do not edit code, data or other docs, do not commit, and do
    not start Minecraft (one game per machine, `tools/game-slot`). Reading code and git history is fine.

**The epithet** under a boss's name on its bar is short and hard-hitting: mostly adjective and noun (the *Molten
Tyrant*, the *Shimmering Brood*), a named person's title (*Lieutenant of Einhar*), never a lore clause. Take it from [epithets.md](epithets.md), or add a row there in the same shape.

**The finisher** (Ian, 2026-12-03): every boss has one, a seize-and-kill it may use only on a spent player (a quarter of
their health or less), with the one shared tell (a crimson ring closing on the ground, the marked player's heartbeat)
and its own signature verb as a way out. Name it, what it looks like and what frees them in a row of
[finishers.md](finishers.md), which holds the shared rule.

## A plan's sections

Use these headings in this order, so the plans compare side by side.

```
# The <Boss>

**Rung / act / level band:** ... **Fight:** <minutes>, <phases> phases. **Status:** built | drafted | new.
**Signature verb:** <one line>.

## Who it is            (lore in three or four sentences, in the Starfall voice; what it was, why it fights)
## Summon and arena     (where, how it is called, the arena's shape and size, the arena rule, anti-cheese, leash)
## Model                (silhouette in one line; overall size in blocks; a part tree with each box's size in
                         pixels and its pivot; texture sheet size; palette from the act's look; glow layer parts;
                         multipart or not and why; a rough side-view sketch in ASCII if it helps)
## Animations           (table: name, trigger (entity event id or synced state), length in ticks, what moves)
## Attacks              (per phase: a table with attack, tell (visual + sound, ticks), effect, counterplay, damage
                         as a share of an on-band player's health; phase transitions and what they look like)
## The memorable moment (the set piece players will talk about: what happens, when, and how it is built)
## Difficulty and fairness (what a first attempt looks like and where groups die; what mastery looks like; why
                         each death reads as the player's mistake; the hardest combination and its way out)
## Adds                 (minions, if any: what they do, their own small model, cap on how many)
## Resonance modes      (Dissonant phase and its modifier drop; Hollow's counter)
## Drops                (core, material and its trait, trophy part, gems, coins; first-kill vs repeat)
## Sound                (the sound events it needs, by name, and what each is like)
## Build plan           (classes and data files; what is reused from the built bosses or Exile Core; what
                         should become a shared boss primitive instead of living in this class; GameTests that
                         prove the fight; bestiary page; for a built boss, what changes from the code as it is)
## Open questions       (at most three, each a real choice for Ian with the options)
```
