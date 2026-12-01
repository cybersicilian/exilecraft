package com.cybersicilian.exile.rules.stealth;

/**
 * Everything one observer's look at one target depends on (#1429, docs/realms.md § R10), measured by Exile Core and
 * judged by {@link Notice}. No Minecraft classes, so the maths is tested here.
 *
 * @param blockLight  block light at the target, 0..15
 * @param skyLight    sky light at the target, 0..15 (how open it is to the sky)
 * @param daylight    how bright the sky is now, 0 (night) to 1 (noon); dusk is between
 * @param moon        the moon's brightness by phase, 0 (new) to 1 (full); counts only at night
 * @param distance    blocks from the observer's eyes to the target
 * @param facing      cosine of the angle between where the observer looks and the target: 1 dead ahead, -1 behind
 * @param cover       how much of the target solid blocks hide from the observer, 0..1
 * @param foliage     how much of it leaves, crops and grass hide, 0..1 (they hide less than stone)
 * @param sneaking    the target is crouched
 * @param speed       the target's speed in blocks per tick (a walk is about 0.1, a sprint about 0.28)
 * @param armour      armour worn by the target, 0 (none) to 1 (full heavy plate); its weight clanks as it moves
 * @param quiet       the target has the Rogue's Stealth perk: it sneaks quieter
 * @param blind       the observer is blinded or in darkness: it only hears
 * @param invisible   the target is invisible: only a shimmer shows, and only close
 */
public record Glimpse(int blockLight, int skyLight, double daylight, double moon, double distance, double facing,
                      double cover, double foliage, boolean sneaking, double speed, double armour, boolean quiet,
                      boolean blind, boolean invisible) {}
