package com.cybersicilian.exile_tinkers.assembly;

import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * A catalogue of {@link Plan}s for the assembly bench: Tinkers' tool-building recipes ({@link ToolPlans#TINKERS}),
 * Exile Tinkers' gun plans, or any other mod's. Register one with {@link ToolPlans#register}.
 */
public interface PlanSource {
    /** Every plan these laid stacks make exactly (none left over or missing). */
    List<Plan> plans(Level level, List<ItemStack> laid);

    /** Whether the stack can be laid on a bench for one of this source's plans, besides a Tinkers part. */
    default boolean lays(ItemStack stack) {
        return false;
    }
}
