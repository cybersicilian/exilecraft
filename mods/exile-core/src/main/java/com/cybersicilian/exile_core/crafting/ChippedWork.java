package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Chipped's benches as work (#2647, ledger {@code mechanic:chipped_bench_skills}, DESIGN-CALLS § Hook leftovers):
 * turning blocks into a variant at any Chipped bench trains Construction, the skill every Chipped variant row already
 * names. One XP for each {@value #BLOCKS_PER_XP} blocks turned (at least one a craft, at most {@value #MOST_PER_CRAFT}),
 * and the first time a player makes a variant it pays as a first ({@link ExileXp#awardFirst}), so trying the catalogue
 * is what trains, not grinding one stack. Called from {@code mixin/ChippedVariantXpMixin} with the count the craft
 * actually turned.
 */
public final class ChippedWork {
    public static final int BLOCKS_PER_XP = 8, MOST_PER_CRAFT = 8;

    private ChippedWork() {}

    public static void made(ServerPlayer player, ItemStack variant, int turned) {
        if (turned <= 0 || variant.isEmpty()) return;
        double xp = Math.min(MOST_PER_CRAFT, Math.max(1, turned / BLOCKS_PER_XP));
        ExileXp.awardFirst(player, Skill.CONSTRUCTION, xp, "chipped:" + BuiltInRegistries.ITEM.getKey(variant.getItem()));
    }
}
