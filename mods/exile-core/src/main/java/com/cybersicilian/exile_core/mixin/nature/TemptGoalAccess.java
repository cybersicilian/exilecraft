package com.cybersicilian.exile_core.mixin.nature;

import java.util.function.Predicate;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** What a mob comes to, for the Bestiary's foods. */
@Mixin(TemptGoal.class)
public interface TemptGoalAccess {
    @Accessor("items")
    Predicate<ItemStack> exile$items();
}
