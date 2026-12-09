package com.cybersicilian.exile_core.compat.pack;

import com.cybersicilian.exile.rules.CalorieReserve;
import com.cybersicilian.exile.rules.Food;
import com.cybersicilian.exile.rules.Stomach;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.PlayerData;
import com.cybersicilian.exile_core.food.FoodStacks;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The backpack feeding upgrade eats as the player would choose to (#951, storage family item 5; ledger
 * {@code sophisticatedbackpacks:feeding_upgrade}): the meal the stomach counts for most first, by the same repeat
 * factor and tier density {@link Stomach#eat} applies, so a pack of bread and stew rotates them instead of emptying the
 * first stack. A meal whose calories would spill past the reserve's room waits (respect calories). Ties keep the pack's
 * slot order. {@code mixin/compat/pack/FeedingUpgradeMealMixin} offers the slots in this order.
 */
public final class PackMeals {
    private PackMeals() {}

    /** The pack's slots in the order the feeding upgrade should try them; slots holding no meal that fits are left out. */
    public static List<Integer> order(ServerPlayer player, IItemHandler inv) {
        PlayerData data = ExileXp.of(player);
        Stomach stomach = data.stomach();
        CalorieReserve reserve = data.calories();
        double room = reserve.max() - reserve.calories();
        List<Integer> slots = new ArrayList<>();
        List<Double> scores = new ArrayList<>();
        for (int s = 0; s < inv.getSlots(); s++) {
            ItemStack stack = inv.getStackInSlot(s);
            Food food = FoodStacks.food(stack);
            if (food == null || food.calories() > room) continue;
            slots.add(s);
            scores.add(score(stomach, food));
        }
        List<Integer> idx = new ArrayList<>();
        for (int i = 0; i < slots.size(); i++) idx.add(i);
        idx.sort(Comparator.comparingDouble((Integer i) -> -scores.get(i))); // stable: ties keep slot order
        List<Integer> out = new ArrayList<>(idx.size());
        for (int i : idx) out.add(slots.get(i));
        return out;
    }

    /** What a serving of {@code food} would count for in {@code stomach}: its repeat factor times its tier density. */
    public static double score(Stomach stomach, Food food) {
        return stomach.repeatFactor(food.id()) * food.tier().density();
    }
}
