package com.cybersicilian.exile.rules.recipes;

/**
 * Soft skill gates on crafting (Ian, 2026-11-30: "I don't want hard progression gates to be so blatant ... bosses
 * should progress things, but I'd like there to be tangible flexibility"). A recipe that asks for a skill level is,
 * unless its rule is hard, never refused below it: a crafter who reaches above their skill may botch the craft,
 * losing the ingredients but still learning from it, and the further short the likelier. The default, not the only gate: "hard locks are ok,
 * but we need to smooth it out" (Ian, same day; README rule 12). The crafting twin of
 * {@link com.cybersicilian.exile.rules.combat.WieldRules}, where an under-skilled wielder swings slower instead of
 * being refused. Pure arithmetic; the game side supplies the levels and the roll.
 */
public final class ReachRules {
    private ReachRules() {}

    /**
     * Every tunable number of the reach rules.
     *
     * @param botchPerLevel chance of a botch added per level short (0.06 = 6% a level)
     * @param maxBotch      the highest botch chance however far short (0.6: even a novice lands two crafts in five)
     */
    public record Config(double botchPerLevel, double maxBotch) {
        public static final Config DEFAULTS = new Config(0.06, 0.6);

        public Config {
            botchPerLevel = Math.max(0, botchPerLevel);
            maxBotch = Math.max(0, Math.min(1, maxBotch));
        }
    }

    /** What reaching for a recipe costs: levels short and the chance a craft botches. */
    public record Reach(int gap, double botchChance) {
        public static final Reach FINE = new Reach(0, 0);

        public boolean reaching() { return gap > 0; }

        /** Whether a craft with this uniform roll in [0, 1) botches. */
        public boolean botches(double roll) { return roll < botchChance; }

        /** Expected crafts' worth of ingredients spent per success: 1 when fine, 2.5 at a 60% botch chance. */
        public double costFactor() { return 1.0 / (1.0 - Math.min(botchChance, 0.999)); }
    }

    public static Reach assess(int requiredLevel, int skillLevel, Config cfg) {
        int gap = Math.max(0, requiredLevel - skillLevel);
        if (gap == 0) return Reach.FINE;
        return new Reach(gap, Math.min(cfg.maxBotch(), gap * cfg.botchPerLevel()));
    }
}
