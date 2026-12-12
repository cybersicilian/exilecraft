package com.cybersicilian.exile.rules;

import java.util.List;

/**
 * Data-driven multiplayer health table for elites and bosses (#3379;
 * docs/inspiration/2026-12-06-mobs-for-scaling.md § P14 and § 3 row 7): characters within {@code rangeBlocks} scale
 * elite and boss max health by the factor listed for 1..{@code maxPlayers} characters present (Terraria Expert style).
 *
 * <p>Pure: zero Minecraft classes.
 */
public final class PartyHealthTable {
    private PartyHealthTable() {}

    /** Configuration row loaded from {@code exile/party_scaling/*.json}. */
    public record Config(double rangeBlocks, int maxPlayers, List<Double> eliteFactors, List<Double> bossFactors) {
        public Config {
            if (rangeBlocks <= 0) rangeBlocks = 48.0;
            if (maxPlayers < 1) maxPlayers = 4;
            eliteFactors = List.copyOf(eliteFactors);
            bossFactors = List.copyOf(bossFactors);
        }

        /** Health multiplier for an elite with {@code playersInRange} characters nearby (1-indexed, capped at {@code maxPlayers}). */
        public double eliteFactor(int playersInRange) {
            return lookup(eliteFactors, playersInRange, 0.45);
        }

        /** Health multiplier for a boss with {@code playersInRange} characters nearby (1-indexed, capped at {@code maxPlayers}). */
        public double bossFactor(int playersInRange) {
            return lookup(bossFactors, playersInRange, RulesConfig.DEFAULTS.bossExtraPerPlayer());
        }

        /** Scaled max health for an elite with {@code baseHealth} and {@code playersInRange} characters nearby. */
        public double eliteHealth(double baseHealth, int playersInRange) {
            return baseHealth * eliteFactor(playersInRange);
        }

        /** Scaled max health for a boss with {@code baseHealth} and {@code playersInRange} characters nearby. */
        public double bossHealth(double baseHealth, int playersInRange) {
            return baseHealth * bossFactor(playersInRange);
        }

        private double lookup(List<Double> factors, int playersInRange, double fallbackExtraPerPlayer) {
            int clamped = Math.max(1, Math.min(maxPlayers, playersInRange));
            if (factors.size() >= clamped) return Math.max(1.0, factors.get(clamped - 1));
            return 1.0 + fallbackExtraPerPlayer * (clamped - 1);
        }
    }

    /** Default table covering 1 to 4 characters in 48-block range. */
    public static final Config DEFAULTS = new Config(
            48.0,
            4,
            List.of(1.0, 1.45, 1.90, 2.35),
            List.of(1.0, 1.75, 2.50, 3.25));
}
