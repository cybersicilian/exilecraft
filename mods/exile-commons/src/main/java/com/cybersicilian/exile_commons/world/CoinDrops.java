package com.cybersicilian.exile_commons.world;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/**
 * Hostile mobs drop coins, but only when a player killed them, so farms don't mint money (design bible).
 * About one copper per two points of max health, with some spread, paid as the fewest coins ({@link CoinLoot}): the
 * coins follow the mob's worth, never the act. Bosses get their own loot tables.
 */
public final class CoinDrops {
    private CoinDrops() {
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        LivingEntity mob = event.getEntity();
        if (mob.level().isClientSide || !(mob instanceof Enemy) || !(event.getSource().getEntity() instanceof Player)) {
            return;
        }
        double base = mob.getMaxHealth() / 2.0;
        long copper = Math.max(1, Math.round(base * (0.75 + mob.getRandom().nextDouble() * 0.5)));
        CoinLoot.emit(copper, stack -> event.getDrops().add(new ItemEntity(mob.level(), mob.getX(), mob.getY(), mob.getZ(), stack)));
    }
}
