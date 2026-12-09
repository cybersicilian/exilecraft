package com.cybersicilian.exile_legends.vermin;

import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.food.FoodStamp;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;

/**
 * What a rat does to food it reaches. Exile Core keeps freshness as a batch day on the stack (FoodStamp), so a rat
 * ages a stamped stack by {@link VerminRules#SPOIL_DAYS}; a stack with no stamp has no freshness to take, so the rat
 * eats one item instead. Stores are containers, stockpile cells (Core's StockpileAccess, where the rat eats one
 * item) and food lying on the ground.
 */
public final class VerminFood {
    private VerminFood() {}

    public static boolean isFood(ItemStack stack) {
        return !stack.isEmpty() && (stack.has(DataComponents.FOOD) || FoodStacks.food(stack) != null);
    }

    /** Spoils one stack at a store (a container, or food on the ground there); returns true when something spoiled. */
    public static boolean spoil(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof Container c) {
            for (int i = 0; i < c.getContainerSize(); i++) {
                ItemStack stack = c.getItem(i);
                if (!isFood(stack)) continue;
                age(stack);
                c.setChanged();
                return true;
            }
        }
        // a stockpile cell: piles hold bare items with no freshness to take, so the rat eats one
        if (!(be instanceof Container) && !ExileServices.stockpiles().take(level, pos, pos, VerminFood::isFood, 1, false).isEmpty()) {
            return true;
        }
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1.5), e -> isFood(e.getItem()))) {
            ItemStack stack = item.getItem().copy();
            age(stack);
            if (stack.isEmpty()) item.discard();
            else item.setItem(stack);
            return true;
        }
        return false;
    }

    static void age(ItemStack stack) {
        FoodStamp s = stack.get(ExileFood.STAMP.get());
        if (s != null) {
            stack.set(ExileFood.STAMP.get(), new FoodStamp(s.batchDay() - VerminRules.SPOIL_DAYS, s.grade(), s.cookLevel(),
                    s.freshDays(), s.rotDays(), s.rots()));
        } else {
            stack.shrink(1);
        }
    }
}
