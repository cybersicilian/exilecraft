package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.Food;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.PlayerData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * Food eaten off a placed block, a bite at a time (#2647, ledger {@code mechanic:alexscaves:edible_terrain}): a
 * block bite never fires the item eating event, so the food table ({@code exile/foods}) would never see it. Each bite
 * feeds {@code 1/bites} of the block's item from the table, calories and stomach both, marks the food eaten for
 * variety, and rolls its share of the food's poison. Taste, table effects and spoilage stay with eating the item,
 * since the placed block does not retain a cook or a signature.
 */
public final class FoodBites {
    private FoodBites() {}

    /** Pass the state from before eating. All supported blocks count up from zero in their bites property. */
    public static void bite(ServerPlayer player, BlockState state) {
        var property = state.getBlock().getStateDefinition().getProperty("bites");
        if (!(property instanceof IntegerProperty bites)) return;
        int index = state.getValue(bites);
        int count = bites.getPossibleValues().size();
        if (index < 0 || index >= count) return;
        Food food = FoodStacks.food(new ItemStack(state.getBlock()));
        if (food == null) return;
        Food share = food.bite(index, count);
        PlayerData data = ExileXp.of(player);
        data.calories().eat(share.calories());
        com.cybersicilian.exile_core.skills.RestPerks.ate(player);
        data.stomach().eat(share, 1.0);
        player.getData(ExileFood.STATE).recordEaten(food.id(), food.tier());
        if (share.poisonChance() > 0 && player.getRandom().nextDouble() < share.poisonChance()) {
            player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 200));
            player.addEffect(new MobEffectInstance(MobEffects.POISON, 100));
        }
    }
}
