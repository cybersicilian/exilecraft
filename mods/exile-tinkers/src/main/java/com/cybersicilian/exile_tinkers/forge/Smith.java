package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.forging.Profile;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.ExileSkills;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.tools.SlotType;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * What the smith's Smithing skill does at the forge (Exile Core's {@code skills/smithing.json}): the
 * {@code smithing.quality} bonus adds grades, {@code smithing.heat_retention} slows a piece's cooling, Smithing 45
 * reads temper colours, Smithing 99 has a chance of a masterwork. Forging, quenching and casting train it.
 */
public final class Smith {
    /** The level at which the temper colours can be read and chosen (unlocks: "ring 5; tempering steels"). */
    public static final int TEMPERING_LEVEL = 45;
    /** The level at which a second metal can be folded into a piece (unlocks: "folding", #302). */
    public static final int FOLDING_LEVEL = 30;
    /** Damascus (Smithing 40): a part this smith folds carries its fold's trait onto the tool (#302). */
    public static final String DAMASCUS = "smithing.damascus";
    /** The level with "a chance of a masterwork", and that chance per perfect piece. */
    public static final int MASTERWORK_LEVEL = 99;
    public static final double MASTERWORK_CHANCE = 0.25;
    /** Smithing XP per ingot worked into a finished part, raised by its grade. */
    static final double XP_PER_INGOT = 8.0;
    /** Draw Out (Smithing 10): a part of two ingots or more is hammered long from one ingot fewer (#2421). */
    public static final String DRAW_OUT = "smithing.draw_out";
    /** Differential Hardening (Smithing 65): only the edge is quenched, so a straw-hard quench never cracks it. */
    public static final String DIFFERENTIAL_HARDENING = "smithing.differential_hardening";
    /** Edge Sense (Smithing 25): a spark only this smith sees marks the pixel the best next blow lands on. */
    public static final String EDGE_SENSE = "smithing.edge_sense";
    /** Bulwark (Smithing 90): armour this smith puts together on the bench takes one more upgrade slot. */
    public static final String BULWARK = "smithing.bulwark";

    private Smith() {
    }

    static boolean edgeSense(ServerPlayer player) {
        return ExileSkills.has(player, EDGE_SENSE);
    }

    /** {@code made} with Bulwark's extra upgrade slot when it is Tinkers armour and its maker holds the perk. */
    public static ItemStack bulwark(ServerPlayer player, ItemStack made) {
        if (made.isEmpty() || !made.is(TinkerTags.Items.ARMOR) || !ExileSkills.has(player, BULWARK)) {
            return made;
        }
        ToolStack tool = ToolStack.copyFrom(made);
        tool.getPersistentData().addSlots(SlotType.UPGRADE, 1);
        return tool.copyStack(made);
    }

    public static double qualityGrades(ServerPlayer player) {
        return ExileSkills.bonus(player, "smithing.quality");
    }

    public static double heatRetention(ServerPlayer player) {
        return ExileSkills.bonus(player, "smithing.heat_retention");
    }

    public static boolean canFold(ServerPlayer player) {
        return ExileSkills.level(player, Skill.SMITHING) >= FOLDING_LEVEL;
    }

    static boolean damascus(ServerPlayer player) {
        return ExileSkills.has(player, DAMASCUS);
    }

    /** Whether this smith can draw a part out to {@code profile} (#2912): the basic profiles from Smithing 1. */
    public static boolean canProfile(ServerPlayer player, Profile profile) {
        return profile.open(ExileSkills.level(player, Skill.SMITHING));
    }

    public static boolean canTemper(ServerPlayer player) {
        return ExileSkills.level(player, Skill.SMITHING) >= TEMPERING_LEVEL;
    }

    /** The ingots this smith lays out for a part: one fewer for a long part under Draw Out. */
    public static int ingots(ServerPlayer player, ForgeTable.Part part) {
        int n = part.ingots();
        // A fixed batch or machined blank has to pay for all its recoverable stock.
        if (part.result() instanceof com.cybersicilian.exile_core.stock.Machining.Blank) return n;
        return n >= 2 && ExileSkills.has(player, DRAW_OUT) ? n - 1 : n;
    }

    /** True when this smith's straw-hard quench can crack the part (not under Differential Hardening). */
    static boolean canCrack(ServerPlayer player) {
        return !ExileSkills.has(player, DIFFERENTIAL_HARDENING);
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
