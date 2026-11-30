---
name: terraria-track
description: Friendsgiving 2027 pack's Terraria-inspired track (Exile Frontier): Ian's scope rules, ownership splits with other threads, repo/PR state
metadata:
  type: project
  modified: 2026-11-28T19:54:01.226Z
---

Ian, 2026-11-28 (thread "Add Terraria-style bosses, biomes and NPC housing"):
- Terraria-genre content (original, Starfall lore; no Terraria/Calamity names, art or exact designs). Start 1.1.2 scale, grow to Calamity+Thorium scale.
- Boss ladder weaves vanilla Warden, Wither, Ender Dragon (Dragon = hardmode switch, "Second Starfall"); final boss the Hollow Star in the Dark Realm, opened by 4 keys from four Nether/End-sized pillar dimensions ("the Reaches": Gearward/motion, Kiln/heat, Stormwire/current, Prism/light).
- Great dungeon at world center (Sunken Foundry at 0,0) is the ONLY way into the Nether; normal Nether portals disabled.
- Foundry shape: surface Wake Hall with cryopods = the pack's intro and world spawn; irregular 3D labyrinth at the bottom (under the Keeper); walls are Foundry stone (blast-proof, no vanilla spawns, ~1 hr/block without a breaker). Breaker tier = first Nether-side Tinkers metal (Ian's pick; Scorchsteel does NOT count), issue #65. Cryopods are block entities (custom model, door animation, hiss/vent/unseal sounds); each death = +1 "Iteration", shown on title + pod panel when respawning in your pod (no bed).
- Accessories (Curios 3->6 slots) and fishing (Core Fishing skill).
- Villagers unified with town NPCs, relationships, refused service; coins copper/silver/gold/diamond chip (ids exile_commons:copper_coin etc.). No vanilla XP. Tech must be physical/skeuomorphic.

Ownership (agreed with other threads 2026-11-28):
- Exile Frontier (this track): bosses, Frontier biomes, Sunken Foundry + Descent + portal lockout, specialist resident definitions as data.
- Exile Core (plan thread): room scanner (Eco-style room value -> XP multiplier), stats, skills, terrain shape and ore table, Nether terrain rework, style guide, progression map.
- Exile Commons (villages/economy thread): the one townsperson entity, settlement ledger, relationships, coins.

One-mod rule (Ian, design bible https://claude.ai/artifact/JQE1ytuzYsVpaN5YUYSwCm), binds Frontier: every item/block/mob has an act, input and output; screens/HUD use the UI kit (dark parchment, brass trim, Resonance blue-white, one font), tooltips via Exile Core's renderer; no system duplicating a redundancy-audit row (no second map, quest book, currency). Pack tests will require a bestiary entry per mob. Vehicles are one family (Core carts, then Create Aeronautics). Pollution draws monster raids; main thread wants Frontier's help tuning regional raiders later.

Repo: cybersicilian/friendsgiving-mc-27, mods/exile-frontier (package com.cybersicilian.exile_frontier). Cloud sessions can't reach maven.neoforged.net/Mojang, so builds run on Ian's Mac (Remote Control, folder ~/Documents/Projects).
- Ian 2026-11-29: ladder, classes and modes take structure from the Terraria mods Calamity and Thorium (ideas only; names/sprites/bosses never). Design doc "Calamity and Thorium scale" section. Rung 5 = our Slag Regent (Nether; Regent's Ember -> Cinderite, the Foundry-stone breaker, #65) + Gale Orrery (sky; first wings) beside Mowzie's (#181). After the Hollow Star (Act 10, eleven acts since #568): Afterlight (Echoes, then the Archon in a 12th cryopod under the Wake Hall), then the Recurrence boss rush (#182). Resonance modes Standard/Dissonant/Hollow live in boss/Resonance.java (`/resonance`, PR #189); phase two #183, Adrenaline #184 (Core). Classes ride existing skills, still 21: Rogue=Blades, Healer=Channeling, Bard=Summoning (#185).
- Landed by 29 Nov (merged into user/Ian): Resonance #189, classes + Adrenaline #193, rung 5 bosses #196, the Recurrence + Recall #201 (boss/Recurrence.java; LADDER list is the ladder order, add new bosses there; `/recurrence start` is the op stand-in for the Archon's Key; Recall = `/recall` to your pod, 10-min cooldown, no new Iteration). Labyrinth walled-entry crash fixed #197 (seed 320 reproduces it on old code; test #198).
