package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.shop.ShopPrice;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Costs for direct hand recipes. Check the full bill first, then apply savings only on success. */
public final class HandCosts {
    private HandCosts() {}

    public static boolean stock(ItemStack stack) {
        return !stack.isEmpty() && !ShopPrice.marked(stack);
    }

    /** How many units can share a single wrapping, coating or dye. */
    public static int batch(ServerPlayer p, ItemStack stack, String perk, int limit) {
        return Math.min(stack.getCount(), ExileSkills.has(p, perk) ? limit : 1);
    }

    /** Spend a secondary ingredient, with a one-in-four saving. Never apply to the workpiece or a recoverable part. */
    public static void reagent(ServerPlayer p, ItemStack supply, String perk) {
        if (!ExileSkills.has(p, perk) || p.getRandom().nextInt(4) != 0) supply.consume(1, p);
    }

    /** Apply normal damage rules to a tool held on the cursor. */
    public static void wear(ServerPlayer p, ItemStack tool, String perk) {
        if (tool.isDamageableItem() && !p.getAbilities().instabuild && !ExileSkills.has(p, perk))
            tool.hurtAndBreak(1, p.serverLevel(), p, item -> {});
    }
}
