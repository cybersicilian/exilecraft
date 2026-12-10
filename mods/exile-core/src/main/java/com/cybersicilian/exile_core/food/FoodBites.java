package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.Food;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.PlayerData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;

/**
 * Food eaten off a placed block, a bite at a time (#2647, ledger {@code mechanic:alexscaves:edible_terrain}): a
 * block bite never fires the item eating event, so the food table ({@code exile/foods}) would never see it. Each bite
 * feeds {@code 1/bites} of the block's item from the table, calories and stomach both, marks the food eaten for
 * variety, and rolls its share of the food's poison. Taste, table effects and spoilage stay with eating the item,
 * which is the way to get them. Today only Alex's Caves' placed dinosaur chops ({@code mixin/DinosaurChopBiteMixin});
 * another mod's bitten block calls {@link #bite} the same way.
 */
public final class FoodBites {
    private FoodBites() {}

    /** One of {@code bites} bites of {@code whole}, eaten by {@code player}. Nothing when the table doesn't know it. */
    public static void bite(ServerPlayer player, ItemStack whole, int bites) {
        Food food = FoodStacks.food(whole);
        if (food == null || bites <= 0) return;
        Food share = new Food(food.id(), Math.max(1, Math.round(food.calories() / (float) bites)),
                food.nutrients().times(1.0 / bites), food.shelf(), food.tier(), food.poisonChance());
        PlayerData data = ExileXp.of(player);
        data.calories().eat(share.calories());
        data.stomach().eat(share, 1.0);
        player.getData(ExileFood.STATE).recordEaten(food.id(), food.tier());
        if (food.poisonChance() > 0 && player.getRandom().nextDouble() < food.poisonChance() / bites) {
            player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 200));
            player.addEffect(new MobEffectInstance(MobEffects.POISON, 100));
        }
    }
}
