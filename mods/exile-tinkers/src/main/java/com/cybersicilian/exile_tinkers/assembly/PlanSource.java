package com.cybersicilian.exile_tinkers.assembly;

import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * A catalogue of {@link Plan}s for the assembly bench: Tinkers' tool-building recipes ({@link ToolPlans#TINKERS}),
 * Exile Tinkers' gun plans, trims ({@link TrimPlans}), or any other mod's. Register one with {@link ToolPlans#register}.
 */
public interface PlanSource {
    /** Every plan these laid stacks make exactly (none left over or missing). */
    List<Plan> plans(Level level, List<ItemStack> laid);

    /** Whether the stack can be laid on a bench for one of this source's plans, besides a Tinkers part. */
    default boolean lays(ItemStack stack) {
        return false;
    }

    /**
     * Whether the stack can be laid beside what is already on the bench ({@code laid}, maybe empty) for one of this
     * source's plans. Sources whose pieces only make sense together (a trim's template and ingot go with armor) answer
     * here; the default is {@link #lays(ItemStack)} whatever is laid.
     */
    default boolean lays(ItemStack stack, List<ItemStack> laid) {
        return lays(stack);
    }

    /** Whether sneak-using the stack on an empty bench starts a plan of this source, besides a Tinkers part. */
    default boolean starts(ItemStack stack) {
        return false;
    }
}
