package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.ExileSkills;
import net.minecraft.server.level.ServerPlayer;

/**
 * What the smith's Smithing skill does at the forge (Exile Core's {@code skills/smithing.json}): the
 * {@code smithing.quality} bonus adds grades, {@code smithing.heat_retention} slows a piece's cooling, Smithing 45
 * reads temper colours, Smithing 99 has a chance of a masterwork. Forging, quenching and casting train it.
 */
public final class Smith {
    /** The level at which the temper colours can be read and chosen (unlocks: "ring 5; tempering steels"). */
    public static final int TEMPERING_LEVEL = 45;
    /** The level with "a chance of a masterwork", and that chance per perfect piece. */
    public static final int MASTERWORK_LEVEL = 99;
    public static final double MASTERWORK_CHANCE = 0.25;
    /** Smithing XP per ingot worked into a finished part, raised by its grade. */
    static final double XP_PER_INGOT = 8.0;

    private Smith() {
    }

    public static double qualityGrades(ServerPlayer player) {
        return ExileSkills.bonus(player, "smithing.quality");
    }

    public static double heatRetention(ServerPlayer player) {
        return ExileSkills.bonus(player, "smithing.heat_retention");
    }

    public static boolean canTemper(ServerPlayer player) {
        return ExileSkills.level(player, Skill.SMITHING) >= TEMPERING_LEVEL;
    }

    public static boolean masterworkRoll(ServerPlayer player) {
        return ExileSkills.level(player, Skill.SMITHING) >= MASTERWORK_LEVEL
                && player.getRandom().nextDouble() < MASTERWORK_CHANCE;
    }

    /** Smithing XP for a finished part; the first of each part and metal counts five times (Core's rule). */
    static void train(ServerPlayer player, String key, int ingots, int grade) {
        ExileXp.awardFirst(player, Skill.SMITHING, XP_PER_INGOT * ingots * (1.0 + 0.25 * grade), "forge:" + key);
    }
}
